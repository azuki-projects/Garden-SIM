require('dotenv').config();

const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const express = require('express');
const cors = require('cors');
const { MongoClient, ObjectId } = require('mongodb');

const app = express();
app.set('trust proxy', 1);
app.use(cors());
app.use(express.json({ limit: '256kb' }));
app.use(express.static(path.join(__dirname, 'public')));

const PORT = Number(process.env.PORT || 3000);
const MONGO_URI = (process.env.URI || process.env.MONGODB_URI || '').trim();
const DB_NAME = (process.env.MONGODB_DB_NAME || 'garden_sim').trim();
const LATEST_VERSION_CODE = Math.max(1, Math.floor(Number(process.env.LATEST_VERSION_CODE || 10)));
const LATEST_VERSION_NAME = (process.env.LATEST_VERSION_NAME || '5.4.0').trim();
const UPDATE_DOWNLOAD_URL = (process.env.UPDATE_DOWNLOAD_URL || '').trim();

const CLOUD_ID_RE = /^GDN-[A-Z0-9]{6}$/;
const ALLOWED_GIFT_TYPES = new Set(['COINS', 'SEEDS', 'COMPOST', 'CROP']);
const ALLOWED_QUALITIES = new Set(['LIGHT', 'NORMAL', 'PLUMP', 'GIANT']);
const CHAT_COOLDOWN_MS = 5000;
const DM_COOLDOWN_MS = 1500;

let db = null;
let playersCol = null;
let giftsCol = null;
let friendsCol = null;
let chatCol = null;
let dmCol = null;

function hashToken(token) {
  return crypto.createHash('sha256').update(String(token)).digest('hex');
}

function sanitizeDisplayName(name) {
  if (typeof name !== 'string') return 'Gardener';
  const cleaned = name.replace(/[^\w\s.\-!]/g, '').trim().slice(0, 20);
  return cleaned.length > 0 ? cleaned : 'Gardener';
}

function sanitizeMessage(msg) {
  if (typeof msg !== 'string') return '';
  return msg.replace(/[\r\n<>]/g, ' ').trim().slice(0, 80);
}

function sanitizeChatMessage(msg) {
  if (typeof msg !== 'string') return '';
  return msg.replace(/[\r\n\t<>]/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 140);
}

function extractBearer(req) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) return '';
  return header.slice(7).trim();
}

function isPlainObject(v) {
  return v !== null && typeof v === 'object' && !Array.isArray(v);
}

function makePairKey(idA, idB) {
  return [idA, idB].sort().join('_');
}

function escapeRegex(str) {
  return str.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

async function connectMongo() {
  if (!MONGO_URI) {
    throw new Error('Missing MongoDB connection string. Set URI (or MONGODB_URI) in server/.env');
  }
  const client = new MongoClient(MONGO_URI);
  await client.connect();
  db = client.db(DB_NAME);

  // Auto-create collections and indexes on startup
  const existing = await db.listCollections({}, { nameOnly: true }).toArray();
  const names = new Set(existing.map((c) => c.name));
  if (!names.has('players')) await db.createCollection('players');
  if (!names.has('gifts')) await db.createCollection('gifts');
  if (!names.has('friends')) await db.createCollection('friends');
  if (!names.has('global_chat')) await db.createCollection('global_chat');
  if (!names.has('private_messages')) await db.createCollection('private_messages');

  playersCol = db.collection('players');
  giftsCol = db.collection('gifts');
  friendsCol = db.collection('friends');
  chatCol = db.collection('global_chat');
  dmCol = db.collection('private_messages');

  await playersCol.createIndex({ cloudId: 1 }, { unique: true });
  await playersCol.createIndex({ 'farmState.totalKgHarvested': -1 });
  await giftsCol.createIndex({ recipientCloudId: 1, status: 1, createdAt: -1 });
  await friendsCol.createIndex({ pairKey: 1 }, { unique: true });
  await friendsCol.createIndex({ recipientCloudId: 1, status: 1, updatedAt: -1 });
  await friendsCol.createIndex({ requesterCloudId: 1, status: 1, updatedAt: -1 });
  await chatCol.createIndex({ createdAt: -1 });
  await dmCol.createIndex({ pairKey: 1, createdAt: -1 });
  console.log(`Connected to MongoDB database "${DB_NAME}" (collections & indexes ready).`);
}

function requireDb(req, res, next) {
  if (!playersCol || !giftsCol || !friendsCol || !chatCol || !dmCol) {
    return res.status(503).json({ error: 'Database not connected' });
  }
  next();
}

async function authenticatePlayer(cloudId, token) {
  if (!CLOUD_ID_RE.test(cloudId) || typeof token !== 'string' || token.length < 16) {
    return { ok: false, status: 401, error: 'Invalid cloud credentials' };
  }
  const player = await playersCol.findOne({ cloudId });
  if (!player) {
    return { ok: false, status: 404, error: 'Player not found; sync first' };
  }
  if (player.syncTokenHash !== hashToken(token)) {
    return { ok: false, status: 403, error: 'Unauthorized sync token for this Cloud ID' };
  }
  return { ok: true, player };
}

function resolveApkPath() {
  const candidates = [
    path.join(__dirname, 'app', 'game.apk'),
    path.join(__dirname, '..', 'app', 'game.apk'),
  ];
  for (const p of candidates) {
    try {
      const stat = fs.statSync(p);
      if (stat.isFile()) {
        return { path: p, stat };
      }
    } catch (_) {
      // Ignore missing candidates
    }
  }
  return null;
}

app.get('/', (req, res) => {
  res.sendFile(path.join(__dirname, 'public', 'index.html'));
});

app.get('/api/download-info', (req, res) => {
  const found = resolveApkPath();
  if (!found) {
    return res.json({
      available: false,
      sizeBytes: 0,
      updatedAt: null,
      expectedPath: 'app/game.apk',
    });
  }
  return res.json({
    available: true,
    sizeBytes: found.stat.size,
    updatedAt: found.stat.mtime.toISOString(),
    expectedPath: 'app/game.apk',
  });
});

function handleApkDownload(req, res) {
  const found = resolveApkPath();
  if (!found) {
    return res.status(404).type('text/plain').send(
      'APK not uploaded yet. Place your APK file at app/game.apk (or server/app/game.apk).'
    );
  }
  res.setHeader('Content-Type', 'application/vnd.android.package-archive');
  res.setHeader('Content-Disposition', 'attachment; filename="GardenSim.apk"');
  return res.sendFile(found.path);
}

app.get('/app/game.apk', handleApkDownload);
app.get('/download', handleApkDownload);
app.get('/download/game.apk', handleApkDownload);

function resolveDownloadUrl() {
  if (UPDATE_DOWNLOAD_URL && /^https?:\/\//i.test(UPDATE_DOWNLOAD_URL)) {
    return UPDATE_DOWNLOAD_URL;
  }
  return '/app/game.apk';
}

function parseVersionParts(raw) {
  if (typeof raw !== 'string') return null;
  const clean = raw.trim().replace(/^v/i, '');
  if (!/^\d+(?:\.\d+){0,3}$/.test(clean)) return null;
  return clean.split('.').map((n) => Number(n));
}

function compareVersionNames(a, b) {
  const pa = parseVersionParts(a);
  const pb = parseVersionParts(b);
  if (!pa || !pb) return null;
  const len = Math.max(pa.length, pb.length);
  for (let i = 0; i < len; i++) {
    const va = pa[i] || 0;
    const vb = pb[i] || 0;
    if (va < vb) return -1;
    if (va > vb) return 1;
  }
  return 0;
}

function buildUpdateInfo(req, rawClientCode, rawClientName) {
  const parsed = Number(rawClientCode);
  const hasCode = Number.isFinite(parsed) && parsed > 0;
  const clientVersionCode = hasCode ? Math.floor(parsed) : LATEST_VERSION_CODE;
  const clientVersionName = typeof rawClientName === 'string' ? rawClientName.trim().slice(0, 24) : '';
  const nameCmp = compareVersionNames(clientVersionName, LATEST_VERSION_NAME);
  const outdated = nameCmp !== null
    ? (nameCmp < 0)
    : (hasCode && clientVersionCode < LATEST_VERSION_CODE);
  return {
    latestVersionCode: LATEST_VERSION_CODE,
    latestVersionName: LATEST_VERSION_NAME,
    clientVersionCode,
    clientVersionName,
    outdated,
    message: outdated
      ? 'Your game version is outdated. Please update it.'
      : `You are up to date (v${LATEST_VERSION_NAME}).`,
    downloadUrl: resolveDownloadUrl(),
  };
}

function attachUpdateCheck(req, payload) {
  const hdrCode = req.get('x-app-version-code');
  const hdrName = req.get('x-app-version-name');
  if ((hdrCode !== undefined && hdrCode !== '') || (hdrName !== undefined && hdrName !== '')) {
    const info = buildUpdateInfo(req, hdrCode, hdrName);
    if (info.outdated) {
      payload.appOutdated = true;
      payload.updateInfo = info;
    }
  }
  return payload;
}

app.get('/api/version', (req, res) => {
  const info = buildUpdateInfo(
    req,
    req.query.versionCode || req.get('x-app-version-code'),
    req.query.versionName || req.get('x-app-version-name')
  );
  return res.json({ ok: true, ...info });
});

app.get('/api/app/version', (req, res) => {
  const info = buildUpdateInfo(
    req,
    req.query.versionCode || req.get('x-app-version-code'),
    req.query.versionName || req.get('x-app-version-name')
  );
  return res.json({ ok: true, ...info });
});

app.get('/api/health', (req, res) => {
  res.json({
    ok: Boolean(playersCol && giftsCol && friendsCol && chatCol && dmCol),
    service: 'garden-sim-mongodb',
    database: DB_NAME,
    latestVersionCode: LATEST_VERSION_CODE,
    latestVersionName: LATEST_VERSION_NAME,
  });
});

/**
 * Auto-creates a player document in MongoDB on first sync, or updates existing save.
 * Display username is non-unique and for display only; cloudId is the unique key.
 */
app.post('/api/players/sync', requireDb, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid JSON body' });

    const cloudId = typeof body.cloudId === 'string' ? body.cloudId.trim().toUpperCase() : '';
    const token = extractBearer(req);
    if (!CLOUD_ID_RE.test(cloudId) || token.length < 16) {
      return res.status(400).json({ error: 'Valid cloudId and Bearer syncToken required' });
    }

    const displayName = sanitizeDisplayName(body.displayName);
    const farmState = isPlainObject(body.farmState) ? body.farmState : null;
    if (!farmState) {
      return res.status(400).json({ error: 'farmState object is required' });
    }

    const now = new Date();
    const tokenHash = hashToken(token);
    const existing = await playersCol.findOne({ cloudId });

    if (!existing) {
      await playersCol.insertOne({
        cloudId,
        syncTokenHash: tokenHash,
        displayName,
        farmState,
        createdAt: now,
        updatedAt: now,
        lastSeenAt: now,
      });
      return res.json(attachUpdateCheck(req, { ok: true, created: true, cloudId, displayName, syncedAt: now.toISOString() }));
    }

    if (existing.syncTokenHash !== tokenHash) {
      return res.status(403).json({ error: 'Sync token mismatch for Cloud ID' });
    }

    await playersCol.updateOne(
      { cloudId },
      {
        $set: {
          displayName,
          farmState,
          updatedAt: now,
          lastSeenAt: now,
        },
      }
    );

    return res.json(attachUpdateCheck(req, { ok: true, created: false, cloudId, displayName, syncedAt: now.toISOString() }));
  } catch (err) {
    console.error('Sync error:', err);
    return res.status(500).json({ error: 'Failed to sync player save' });
  }
});

/**
 * Loads saved farmState from MongoDB (authenticated by Bearer syncToken).
 */
app.post('/api/players/load', requireDb, async (req, res) => {
  try {
    const body = req.body;
    const cloudId = isPlainObject(body) && typeof body.cloudId === 'string'
      ? body.cloudId.trim().toUpperCase()
      : '';
    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    return res.json(attachUpdateCheck(req, {
      ok: true,
      cloudId: auth.player.cloudId,
      displayName: auth.player.displayName,
      farmState: auth.player.farmState,
      updatedAt: auth.player.updatedAt,
    }));
  } catch (err) {
    console.error('Load error:', err);
    return res.status(500).json({ error: 'Failed to load player save' });
  }
});

/**
 * Public display-only lookup by Cloud ID.
 */
app.get('/api/players/lookup/:cloudId', requireDb, async (req, res) => {
  try {
    const cloudId = String(req.params.cloudId || '').trim().toUpperCase();
    if (!CLOUD_ID_RE.test(cloudId)) {
      return res.status(400).json({ error: 'Invalid Cloud ID format (expected GDN-XXXXXX)' });
    }
    const player = await playersCol.findOne(
      { cloudId },
      { projection: { _id: 0, cloudId: 1, displayName: 1, 'farmState.level': 1, 'farmState.totalKgHarvested': 1 } }
    );
    if (!player) {
      return res.json({ exists: false, cloudId, displayName: 'Offline Gardener' });
    }
    return res.json({
      exists: true,
      cloudId: player.cloudId,
      displayName: player.displayName || 'Gardener',
      level: player.farmState && Number(player.farmState.level) ? Number(player.farmState.level) : 1,
    });
  } catch (err) {
    console.error('Lookup error:', err);
    return res.status(500).json({ error: 'Lookup failed' });
  }
});

/**
 * Global Leaderboard ranked by Total Weight Harvested (kg), then Level & Coins.
 */
app.get('/api/leaderboard', requireDb, async (req, res) => {
  try {
    const docs = await playersCol
      .find(
        {},
        {
          projection: {
            _id: 0,
            cloudId: 1,
            displayName: 1,
            'farmState.level': 1,
            'farmState.coins': 1,
            'farmState.totalKgHarvested': 1,
            'farmState.plotCount': 1,
          },
        }
      )
      .sort({ 'farmState.totalKgHarvested': -1, 'farmState.level': -1, 'farmState.coins': -1 })
      .limit(25)
      .toArray();

    return res.json(attachUpdateCheck(req, {
      ok: true,
      entries: docs.map((p, idx) => ({
        rank: idx + 1,
        cloudId: p.cloudId,
        displayName: p.displayName || 'Gardener',
        level: p.farmState && Number(p.farmState.level) ? Number(p.farmState.level) : 1,
        coins: p.farmState && Number(p.farmState.coins) ? Number(p.farmState.coins) : 0,
        totalKg: p.farmState && Number(p.farmState.totalKgHarvested) ? Number(p.farmState.totalKgHarvested) : 0,
        plotCount: p.farmState && Number(p.farmState.plotCount) ? Number(p.farmState.plotCount) : 12,
      })),
    }));
  } catch (err) {
    console.error('Leaderboard error:', err);
    return res.status(500).json({ error: 'Failed to load leaderboard' });
  }
});

/**
 * Send one or multiple gifts to an online OR offline player by recipientCloudId.
 * Supports unlimited COINS sharing and batch `items` array for multi-gifting.
 * Stored in MongoDB gifts inbox with status "PENDING" until claimed.
 */
app.post('/api/gifts/send', requireDb, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const senderCloudId = typeof body.senderCloudId === 'string' ? body.senderCloudId.trim().toUpperCase() : '';
    const recipientCloudId = typeof body.recipientCloudId === 'string' ? body.recipientCloudId.trim().toUpperCase() : '';

    const auth = await authenticatePlayer(senderCloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    if (!CLOUD_ID_RE.test(recipientCloudId)) {
      return res.status(400).json({ error: 'Recipient Cloud ID must match GDN-XXXXXX' });
    }
    if (recipientCloudId === senderCloudId) {
      return res.status(400).json({ error: 'Cannot send a gift to your own Cloud ID' });
    }

    const rawItems = Array.isArray(body.items) && body.items.length > 0
      ? body.items.slice(0, 50)
      : [body];

    const now = new Date();
    const senderName = auth.player.displayName || sanitizeDisplayName(body.senderDisplayName);
    const sharedMessage = sanitizeMessage(body.message);
    const docs = [];

    for (const raw of rawItems) {
      if (!isPlainObject(raw)) {
        return res.status(400).json({ error: 'Invalid gift item entry' });
      }
      const giftType = typeof raw.giftType === 'string' ? raw.giftType.trim().toUpperCase() : '';
      if (!ALLOWED_GIFT_TYPES.has(giftType)) {
        return res.status(400).json({ error: 'Unsupported giftType' });
      }

      const rawAmount = Number(raw.amount ?? 1);
      if (!Number.isFinite(rawAmount) || rawAmount < 1) {
        return res.status(400).json({ error: 'Gift amount must be at least 1' });
      }
      // Unlimited coin sharing up to double-precision max suffix; seeds/compost/crops bounded sensibly
      const amount = giftType === 'COINS'
        ? Math.min(1e300, Math.floor(rawAmount))
        : Math.max(1, Math.min(9999, Math.floor(rawAmount)));

      const cropIndex = Math.max(0, Math.min(25, Math.floor(Number(raw.cropIndex || 0))));
      const rawWeight = Number(raw.weightKg ?? 0.5);
      const weightKg = Number.isFinite(rawWeight)
        ? Math.max(0.1, Math.min(500, Math.round(rawWeight * 100) / 100))
        : 0.5;
      const quality = typeof raw.quality === 'string' && ALLOWED_QUALITIES.has(raw.quality.toUpperCase())
        ? raw.quality.toUpperCase()
        : 'NORMAL';
      const rawMask = Number(raw.mutationsMask || 0);
      const mutationsMask = giftType === 'CROP' && Number.isFinite(rawMask)
        ? Math.max(0, Math.min(1023, Math.floor(rawMask)))
        : 0;

      docs.push({
        senderCloudId,
        senderDisplayName: senderName,
        recipientCloudId,
        giftType,
        cropIndex,
        amount,
        weightKg,
        quality,
        mutationsMask,
        message: sanitizeMessage(raw.message !== undefined ? raw.message : sharedMessage),
        status: 'PENDING',
        createdAt: now,
      });
    }

    if (docs.length === 1) {
      const result = await giftsCol.insertOne(docs[0]);
      return res.json(attachUpdateCheck(req, {
        ok: true,
        count: 1,
        giftId: result.insertedId.toString(),
        recipientCloudId,
        status: 'PENDING',
      }));
    }

    const batchResult = await giftsCol.insertMany(docs);
    return res.json(attachUpdateCheck(req, {
      ok: true,
      count: batchResult.insertedCount || docs.length,
      recipientCloudId,
      status: 'PENDING',
    }));
  } catch (err) {
    console.error('Send gift error:', err);
    return res.status(500).json({ error: 'Failed to deliver gift' });
  }
});

/**
 * Fetch pending inbox gifts for a player (gifts sent while offline or online).
 */
app.get('/api/gifts/inbox/:cloudId', requireDb, async (req, res) => {
  try {
    const cloudId = String(req.params.cloudId || '').trim().toUpperCase();
    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    const items = await giftsCol
      .find({ recipientCloudId: cloudId, status: 'PENDING' })
      .sort({ createdAt: -1 })
      .limit(100)
      .toArray();

    return res.json(attachUpdateCheck(req, {
      ok: true,
      gifts: items.map((g) => ({
        giftId: g._id.toString(),
        senderCloudId: g.senderCloudId,
        senderDisplayName: g.senderDisplayName || 'Gardener',
        giftType: g.giftType,
        cropIndex: g.cropIndex,
        amount: g.amount,
        weightKg: g.weightKg,
        quality: g.quality,
        mutationsMask: Number(g.mutationsMask || 0),
        message: g.message || '',
        createdAt: g.createdAt,
      })),
    }));
  } catch (err) {
    console.error('Inbox error:', err);
    return res.status(500).json({ error: 'Failed to load inbox' });
  }
});

/**
 * Atomically claim a pending gift from the player's inbox.
 */
app.post('/api/gifts/claim', requireDb, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const cloudId = typeof body.cloudId === 'string' ? body.cloudId.trim().toUpperCase() : '';
    const giftId = typeof body.giftId === 'string' ? body.giftId.trim() : '';

    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    if (!ObjectId.isValid(giftId)) {
      return res.status(400).json({ error: 'Invalid giftId' });
    }

    const claimed = await giftsCol.findOneAndUpdate(
      {
        _id: new ObjectId(giftId),
        recipientCloudId: cloudId,
        status: 'PENDING',
      },
      {
        $set: {
          status: 'CLAIMED',
          claimedAt: new Date(),
        },
      },
      { returnDocument: 'after' }
    );

    if (!claimed) {
      return res.status(404).json({ error: 'Gift already claimed or not found' });
    }

    return res.json({
      ok: true,
      gift: {
        giftId: claimed._id.toString(),
        senderCloudId: claimed.senderCloudId,
        senderDisplayName: claimed.senderDisplayName || 'Gardener',
        giftType: claimed.giftType,
        cropIndex: claimed.cropIndex,
        amount: claimed.amount,
        weightKg: claimed.weightKg,
        quality: claimed.quality,
        mutationsMask: Number(claimed.mutationsMask || 0),
        message: claimed.message || '',
      },
    });
  } catch (err) {
    console.error('Claim error:', err);
    return res.status(500).json({ error: 'Failed to claim gift' });
  }
});

/**
 * List accepted friends + incoming/outgoing pending friend requests for a player.
 */
app.get('/api/friends/list/:cloudId', requireDb, async (req, res) => {
  try {
    const cloudId = String(req.params.cloudId || '').trim().toUpperCase();
    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    const relDocs = await friendsCol
      .find({
        $or: [{ requesterCloudId: cloudId }, { recipientCloudId: cloudId }],
      })
      .sort({ updatedAt: -1 })
      .limit(120)
      .toArray();

    const otherIds = new Set();
    for (const rel of relDocs) {
      otherIds.add(rel.requesterCloudId === cloudId ? rel.recipientCloudId : rel.requesterCloudId);
    }

    const playerMap = new Map();
    if (otherIds.size > 0) {
      const profiles = await playersCol
        .find(
          { cloudId: { $in: Array.from(otherIds) } },
          {
            projection: {
              _id: 0,
              cloudId: 1,
              displayName: 1,
              'farmState.level': 1,
              'farmState.totalKgHarvested': 1,
            },
          }
        )
        .toArray();
      for (const p of profiles) {
        playerMap.set(p.cloudId, p);
      }
    }

    const friends = [];
    const incoming = [];
    const outgoing = [];

    for (const rel of relDocs) {
      const isRequester = rel.requesterCloudId === cloudId;
      const otherId = isRequester ? rel.recipientCloudId : rel.requesterCloudId;
      const profile = playerMap.get(otherId);
      const displayName = (profile && profile.displayName)
        || (isRequester ? rel.recipientDisplayName : rel.requesterDisplayName)
        || 'Gardener';
      const level = profile && profile.farmState && Number(profile.farmState.level)
        ? Number(profile.farmState.level) : 1;
      const totalKg = profile && profile.farmState && Number(profile.farmState.totalKgHarvested)
        ? Number(profile.farmState.totalKgHarvested) : 0;

      if (rel.status === 'ACCEPTED') {
        friends.push({ cloudId: otherId, displayName, level, totalKg });
      } else if (rel.status === 'PENDING') {
        if (isRequester) {
          outgoing.push({ cloudId: otherId, displayName, level });
        } else {
          incoming.push({ cloudId: otherId, displayName, level });
        }
      }
    }

    return res.json(attachUpdateCheck(req, {
      ok: true,
      friends,
      incoming,
      outgoing,
    }));
  } catch (err) {
    console.error('Friends list error:', err);
    return res.status(500).json({ error: 'Failed to load friends' });
  }
});

/**
 * Discover registered cloud gardeners to add as friends (with optional ?q= filter).
 */
app.get('/api/friends/discover/:cloudId', requireDb, async (req, res) => {
  try {
    const cloudId = String(req.params.cloudId || '').trim().toUpperCase();
    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    const rawQ = typeof req.query.q === 'string'
      ? req.query.q.replace(/[^\w\s.\-!]/g, '').trim().slice(0, 20)
      : '';

    const filter = { cloudId: { $ne: cloudId } };
    if (rawQ.length > 0) {
      const rx = new RegExp(escapeRegex(rawQ), 'i');
      filter.$or = [{ cloudId: rx }, { displayName: rx }];
    }

    const candidates = await playersCol
      .find(filter, {
        projection: {
          _id: 0,
          cloudId: 1,
          displayName: 1,
          'farmState.level': 1,
          'farmState.totalKgHarvested': 1,
        },
      })
      .sort({ lastSeenAt: -1 })
      .limit(25)
      .toArray();

    const relDocs = await friendsCol
      .find({
        $or: [{ requesterCloudId: cloudId }, { recipientCloudId: cloudId }],
      })
      .toArray();

    const relMap = new Map();
    for (const rel of relDocs) {
      const isRequester = rel.requesterCloudId === cloudId;
      const otherId = isRequester ? rel.recipientCloudId : rel.requesterCloudId;
      if (rel.status === 'ACCEPTED') {
        relMap.set(otherId, 'FRIEND');
      } else if (rel.status === 'PENDING') {
        relMap.set(otherId, isRequester ? 'OUTGOING' : 'INCOMING');
      }
    }

    return res.json(attachUpdateCheck(req, {
      ok: true,
      players: candidates.map((p) => ({
        cloudId: p.cloudId,
        displayName: p.displayName || 'Gardener',
        level: p.farmState && Number(p.farmState.level) ? Number(p.farmState.level) : 1,
        totalKg: p.farmState && Number(p.farmState.totalKgHarvested) ? Number(p.farmState.totalKgHarvested) : 0,
        relation: relMap.get(p.cloudId) || 'NONE',
      })),
    }));
  } catch (err) {
    console.error('Discover friends error:', err);
    return res.status(500).json({ error: 'Failed to search players' });
  }
});

/**
 * Send a friend request to targetCloudId (auto-accepts if target already sent you one).
 */
app.post('/api/friends/request', requireDb, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const cloudId = typeof body.cloudId === 'string' ? body.cloudId.trim().toUpperCase() : '';
    const targetCloudId = typeof body.targetCloudId === 'string' ? body.targetCloudId.trim().toUpperCase() : '';

    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    if (!CLOUD_ID_RE.test(targetCloudId)) {
      return res.status(400).json({ error: 'Friend Cloud ID must match GDN-XXXXXX' });
    }
    if (targetCloudId === cloudId) {
      return res.status(400).json({ error: 'You cannot add yourself as a friend' });
    }

    const targetPlayer = await playersCol.findOne(
      { cloudId: targetCloudId },
      { projection: { _id: 0, cloudId: 1, displayName: 1 } }
    );
    if (!targetPlayer) {
      return res.status(404).json({ error: 'Player ID not found — ask them to Save/Sync first' });
    }

    const pairKey = makePairKey(cloudId, targetCloudId);
    const existing = await friendsCol.findOne({ pairKey });
    const now = new Date();

    if (existing) {
      if (existing.status === 'ACCEPTED') {
        return res.json(attachUpdateCheck(req, {
          ok: true,
          status: 'ACCEPTED',
          message: 'Already friends with ' + (targetPlayer.displayName || targetCloudId) + '!',
        }));
      }
      if (existing.status === 'PENDING') {
        if (existing.requesterCloudId === targetCloudId) {
          await friendsCol.updateOne(
            { pairKey },
            { $set: { status: 'ACCEPTED', acceptedAt: now, updatedAt: now } }
          );
          return res.json(attachUpdateCheck(req, {
            ok: true,
            status: 'ACCEPTED',
            message: 'Accepted! You and ' + (targetPlayer.displayName || targetCloudId) + ' are now friends!',
          }));
        }
        return res.json(attachUpdateCheck(req, {
          ok: true,
          status: 'PENDING',
          message: 'Friend request already pending for ' + targetCloudId,
        }));
      }
    }

    await friendsCol.insertOne({
      pairKey,
      requesterCloudId: cloudId,
      requesterDisplayName: auth.player.displayName || 'Gardener',
      recipientCloudId: targetCloudId,
      recipientDisplayName: targetPlayer.displayName || 'Gardener',
      status: 'PENDING',
      createdAt: now,
      updatedAt: now,
    });

    return res.json(attachUpdateCheck(req, {
      ok: true,
      status: 'PENDING',
      message: 'Friend request sent to ' + (targetPlayer.displayName || targetCloudId) + '!',
    }));
  } catch (err) {
    console.error('Friend request error:', err);
    return res.status(500).json({ error: 'Failed to send friend request' });
  }
});

/**
 * Accept, decline, or cancel a pending friend request.
 */
app.post('/api/friends/respond', requireDb, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const cloudId = typeof body.cloudId === 'string' ? body.cloudId.trim().toUpperCase() : '';
    const targetCloudId = typeof body.targetCloudId === 'string' ? body.targetCloudId.trim().toUpperCase() : '';
    const action = typeof body.action === 'string' ? body.action.trim().toUpperCase() : '';

    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    if (!CLOUD_ID_RE.test(targetCloudId) || !['ACCEPT', 'DECLINE', 'CANCEL'].includes(action)) {
      return res.status(400).json({ error: 'Invalid friend request response parameters' });
    }

    const pairKey = makePairKey(cloudId, targetCloudId);
    const now = new Date();

    if (action === 'ACCEPT') {
      const updated = await friendsCol.findOneAndUpdate(
        { pairKey, recipientCloudId: cloudId, requesterCloudId: targetCloudId, status: 'PENDING' },
        { $set: { status: 'ACCEPTED', acceptedAt: now, updatedAt: now } },
        { returnDocument: 'after' }
      );
      if (!updated) {
        return res.status(404).json({ error: 'Pending friend request not found' });
      }
      return res.json(attachUpdateCheck(req, {
        ok: true,
        status: 'ACCEPTED',
        message: 'Friend request accepted!',
      }));
    }

    if (action === 'DECLINE') {
      const del = await friendsCol.deleteOne({
        pairKey,
        recipientCloudId: cloudId,
        requesterCloudId: targetCloudId,
        status: 'PENDING',
      });
      if (!del.deletedCount) {
        return res.status(404).json({ error: 'Pending friend request not found' });
      }
      return res.json(attachUpdateCheck(req, {
        ok: true,
        status: 'DECLINED',
        message: 'Friend request declined',
      }));
    }

    // CANCEL outgoing request
    const del = await friendsCol.deleteOne({
      pairKey,
      requesterCloudId: cloudId,
      recipientCloudId: targetCloudId,
      status: 'PENDING',
    });
    if (!del.deletedCount) {
      return res.status(404).json({ error: 'Outgoing request not found' });
    }
    return res.json(attachUpdateCheck(req, {
      ok: true,
      status: 'CANCELLED',
      message: 'Friend request cancelled',
    }));
  } catch (err) {
    console.error('Friend respond error:', err);
    return res.status(500).json({ error: 'Failed to update friend request' });
  }
});

/**
 * Remove an existing accepted friend.
 */
app.post('/api/friends/remove', requireDb, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const cloudId = typeof body.cloudId === 'string' ? body.cloudId.trim().toUpperCase() : '';
    const targetCloudId = typeof body.targetCloudId === 'string' ? body.targetCloudId.trim().toUpperCase() : '';

    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    if (!CLOUD_ID_RE.test(targetCloudId)) {
      return res.status(400).json({ error: 'Invalid targetCloudId' });
    }

    const pairKey = makePairKey(cloudId, targetCloudId);
    const del = await friendsCol.deleteOne({
      pairKey,
      status: 'ACCEPTED',
      $or: [{ requesterCloudId: cloudId }, { recipientCloudId: cloudId }],
    });

    if (!del.deletedCount) {
      return res.status(404).json({ error: 'Friendship not found' });
    }
    return res.json(attachUpdateCheck(req, {
      ok: true,
      message: 'Removed from friends list',
    }));
  } catch (err) {
    console.error('Remove friend error:', err);
    return res.status(500).json({ error: 'Failed to remove friend' });
  }
});

async function fetchPrivateMessages(pairKey, limit) {
  const docs = await dmCol
    .find({ pairKey })
    .sort({ createdAt: -1 })
    .limit(limit)
    .toArray();
  return docs.reverse().map((m) => ({
    id: String(m._id),
    senderCloudId: m.senderCloudId,
    senderDisplayName: m.senderDisplayName || 'Gardener',
    senderLevel: Number(m.senderLevel) || 1,
    message: m.message || '',
    createdAtMs: m.createdAt ? new Date(m.createdAt).getTime() : Date.now(),
  }));
}

/**
 * Fetch 1-on-1 private chat history with an accepted friend.
 */
app.get('/api/friends/dm/:cloudId/:friendCloudId', requireDb, async (req, res) => {
  try {
    const cloudId = String(req.params.cloudId || '').trim().toUpperCase();
    const friendCloudId = String(req.params.friendCloudId || '').trim().toUpperCase();
    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    if (!CLOUD_ID_RE.test(friendCloudId) || friendCloudId === cloudId) {
      return res.status(400).json({ error: 'Invalid friend Cloud ID' });
    }

    const pairKey = makePairKey(cloudId, friendCloudId);
    const rel = await friendsCol.findOne({ pairKey, status: 'ACCEPTED' });
    if (!rel) {
      return res.status(403).json({ error: 'You can only private chat with accepted friends' });
    }

    const rawLimit = Number(req.query.limit || 50);
    const limit = Math.max(1, Math.min(80, Number.isFinite(rawLimit) ? Math.floor(rawLimit) : 50));
    const messages = await fetchPrivateMessages(pairKey, limit);
    return res.json(attachUpdateCheck(req, {
      ok: true,
      cooldownMs: DM_COOLDOWN_MS,
      messages,
    }));
  } catch (err) {
    console.error('Private DM fetch error:', err);
    return res.status(500).json({ error: 'Failed to load private messages' });
  }
});

/**
 * Send a 1-on-1 private message to an accepted friend.
 */
app.post('/api/friends/dm/send', requireDb, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const cloudId = typeof body.cloudId === 'string' ? body.cloudId.trim().toUpperCase() : '';
    const friendCloudId = typeof body.friendCloudId === 'string' ? body.friendCloudId.trim().toUpperCase() : '';
    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    if (!CLOUD_ID_RE.test(friendCloudId) || friendCloudId === cloudId) {
      return res.status(400).json({ error: 'Invalid friend Cloud ID' });
    }

    const cleanMsg = sanitizeChatMessage(body.message);
    if (!cleanMsg) {
      return res.status(400).json({ error: 'Message cannot be empty' });
    }

    const pairKey = makePairKey(cloudId, friendCloudId);
    const rel = await friendsCol.findOne({ pairKey, status: 'ACCEPTED' });
    if (!rel) {
      return res.status(403).json({ error: 'You can only private chat with accepted friends' });
    }

    const now = new Date();
    const cutoff = new Date(now.getTime() - DM_COOLDOWN_MS);
    const rateOk = await playersCol.findOneAndUpdate(
      {
        cloudId,
        $or: [
          { lastDmAt: { $exists: false } },
          { lastDmAt: null },
          { lastDmAt: { $lte: cutoff } },
        ],
      },
      { $set: { lastDmAt: now, lastSeenAt: now } },
      { returnDocument: 'after' }
    );

    if (!rateOk) {
      const lastTs = auth.player.lastDmAt ? new Date(auth.player.lastDmAt).getTime() : 0;
      const elapsed = Math.max(0, now.getTime() - lastTs);
      const retryAfterMs = Math.max(200, DM_COOLDOWN_MS - elapsed);
      return res.status(429).json({
        error: `Wait ${Math.ceil(retryAfterMs / 1000)}s before sending again`,
        retryAfterMs,
      });
    }

    const senderLevel = Number(auth.player.farmState && auth.player.farmState.level) || 1;
    const senderDisplayName = sanitizeDisplayName(auth.player.displayName);
    await dmCol.insertOne({
      pairKey,
      senderCloudId: cloudId,
      recipientCloudId: friendCloudId,
      senderDisplayName,
      senderLevel,
      message: cleanMsg,
      createdAt: now,
    });

    const messages = await fetchPrivateMessages(pairKey, 50);
    return res.json(attachUpdateCheck(req, {
      ok: true,
      cooldownMs: DM_COOLDOWN_MS,
      messages,
    }));
  } catch (err) {
    console.error('Private DM send error:', err);
    return res.status(500).json({ error: 'Failed to send private message' });
  }
});

async function fetchRecentChatMessages(limit) {
  const docs = await chatCol
    .find({})
    .sort({ createdAt: -1 })
    .limit(limit)
    .toArray();
  return docs.reverse().map((m) => ({
    id: String(m._id),
    senderCloudId: m.senderCloudId,
    senderDisplayName: m.senderDisplayName || 'Gardener',
    senderLevel: Number(m.senderLevel) || 1,
    message: m.message || '',
    createdAtMs: m.createdAt ? new Date(m.createdAt).getTime() : Date.now(),
  }));
}

/**
 * Fetch latest global chat messages.
 */
app.get('/api/chat', requireDb, async (req, res) => {
  try {
    const rawLimit = Number(req.query.limit || 40);
    const limit = Math.max(1, Math.min(60, Number.isFinite(rawLimit) ? Math.floor(rawLimit) : 40));
    const messages = await fetchRecentChatMessages(limit);
    return res.json(attachUpdateCheck(req, {
      ok: true,
      cooldownMs: CHAT_COOLDOWN_MS,
      messages,
    }));
  } catch (err) {
    console.error('Global chat fetch error:', err);
    return res.status(500).json({ error: 'Failed to load global chat' });
  }
});

/**
 * Post a global chat message (enforces 5-second per-player cooldown atomically).
 */
app.post('/api/chat', requireDb, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const cloudId = typeof body.cloudId === 'string' ? body.cloudId.trim().toUpperCase() : '';
    const auth = await authenticatePlayer(cloudId, extractBearer(req));
    if (!auth.ok) return res.status(auth.status).json({ error: auth.error });

    const cleanMsg = sanitizeChatMessage(body.message);
    if (!cleanMsg) {
      return res.status(400).json({ error: 'Message cannot be empty' });
    }

    const now = new Date();
    const cutoff = new Date(now.getTime() - CHAT_COOLDOWN_MS);
    const rateOk = await playersCol.findOneAndUpdate(
      {
        cloudId,
        $or: [
          { lastChatAt: { $exists: false } },
          { lastChatAt: null },
          { lastChatAt: { $lte: cutoff } },
        ],
      },
      { $set: { lastChatAt: now, lastSeenAt: now } },
      { returnDocument: 'after' }
    );

    if (!rateOk) {
      const lastTs = auth.player.lastChatAt ? new Date(auth.player.lastChatAt).getTime() : 0;
      const elapsed = Math.max(0, now.getTime() - lastTs);
      const retryAfterMs = Math.max(250, CHAT_COOLDOWN_MS - elapsed);
      return res.status(429).json({
        error: `Wait ${Math.ceil(retryAfterMs / 1000)}s before chatting again`,
        retryAfterMs,
      });
    }

    const senderLevel = Number(auth.player.farmState && auth.player.farmState.level) || 1;
    const senderDisplayName = sanitizeDisplayName(auth.player.displayName);
    const doc = {
      senderCloudId: cloudId,
      senderDisplayName,
      senderLevel,
      message: cleanMsg,
      createdAt: now,
    };
    const ins = await chatCol.insertOne(doc);

    const messages = await fetchRecentChatMessages(40);
    return res.json(attachUpdateCheck(req, {
      ok: true,
      cooldownMs: CHAT_COOLDOWN_MS,
      message: {
        id: String(ins.insertedId),
        senderCloudId: cloudId,
        senderDisplayName,
        senderLevel,
        message: cleanMsg,
        createdAtMs: now.getTime(),
      },
      messages,
    }));
  } catch (err) {
    console.error('Global chat post error:', err);
    return res.status(500).json({ error: 'Failed to send chat message' });
  }
});

app.listen(PORT, () => {
  console.log(`Garden Sim web & API server listening on port ${PORT}`);
});

connectMongo().catch((err) => {
  console.warn('MongoDB not connected yet:', err.message);
});
