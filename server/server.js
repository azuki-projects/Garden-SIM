require('dotenv').config();

const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const express = require('express');
const cors = require('cors');
const { MongoClient, ObjectId } = require('mongodb');

const app = express();
app.use(cors());
app.use(express.json({ limit: '64kb' }));
app.use(express.static(path.join(__dirname, 'public')));

const PORT = Number(process.env.PORT || 3000);
const MONGO_URI = (process.env.URI || process.env.MONGODB_URI || '').trim();
const DB_NAME = (process.env.MONGODB_DB_NAME || 'garden_sim').trim();

const CLOUD_ID_RE = /^GDN-[A-Z0-9]{6}$/;
const ALLOWED_GIFT_TYPES = new Set(['COINS', 'SEEDS', 'COMPOST', 'CROP']);
const ALLOWED_QUALITIES = new Set(['LIGHT', 'NORMAL', 'PLUMP', 'GIANT']);

let db = null;
let playersCol = null;
let giftsCol = null;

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

function extractBearer(req) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) return '';
  return header.slice(7).trim();
}

function isPlainObject(v) {
  return v !== null && typeof v === 'object' && !Array.isArray(v);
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

  playersCol = db.collection('players');
  giftsCol = db.collection('gifts');

  await playersCol.createIndex({ cloudId: 1 }, { unique: true });
  await playersCol.createIndex({ 'farmState.totalKgHarvested': -1 });
  await giftsCol.createIndex({ recipientCloudId: 1, status: 1, createdAt: -1 });
  console.log(`Connected to MongoDB database "${DB_NAME}" (collections & indexes ready).`);
}

function requireDb(req, res, next) {
  if (!playersCol || !giftsCol) {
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

app.get('/api/health', (req, res) => {
  res.json({
    ok: Boolean(playersCol && giftsCol),
    service: 'garden-sim-mongodb',
    database: DB_NAME,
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
      return res.json({ ok: true, created: true, cloudId, displayName, syncedAt: now.toISOString() });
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

    return res.json({ ok: true, created: false, cloudId, displayName, syncedAt: now.toISOString() });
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

    return res.json({
      ok: true,
      cloudId: auth.player.cloudId,
      displayName: auth.player.displayName,
      farmState: auth.player.farmState,
      updatedAt: auth.player.updatedAt,
    });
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

    return res.json({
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
    });
  } catch (err) {
    console.error('Leaderboard error:', err);
    return res.status(500).json({ error: 'Failed to load leaderboard' });
  }
});

/**
 * Send a gift to an online OR offline player by recipientCloudId.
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

    const giftType = typeof body.giftType === 'string' ? body.giftType.trim().toUpperCase() : '';
    if (!ALLOWED_GIFT_TYPES.has(giftType)) {
      return res.status(400).json({ error: 'Unsupported giftType' });
    }

    const amount = Math.max(1, Math.min(1000, Math.floor(Number(body.amount || 1))));
    const cropIndex = Math.max(0, Math.min(11, Math.floor(Number(body.cropIndex || 0))));
    const weightKg = Math.max(0.1, Math.min(35, Math.round(Number(body.weightKg || 0.5) * 100) / 100));
    const quality = typeof body.quality === 'string' && ALLOWED_QUALITIES.has(body.quality.toUpperCase())
      ? body.quality.toUpperCase()
      : 'NORMAL';

    const now = new Date();
    const doc = {
      senderCloudId,
      senderDisplayName: auth.player.displayName || sanitizeDisplayName(body.senderDisplayName),
      recipientCloudId,
      giftType,
      cropIndex,
      amount,
      weightKg,
      quality,
      message: sanitizeMessage(body.message),
      status: 'PENDING',
      createdAt: now,
    };

    const result = await giftsCol.insertOne(doc);
    return res.json({
      ok: true,
      giftId: result.insertedId.toString(),
      recipientCloudId,
      status: 'PENDING',
    });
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
      .limit(30)
      .toArray();

    return res.json({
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
        message: g.message || '',
        createdAt: g.createdAt,
      })),
    });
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
        message: claimed.message || '',
      },
    });
  } catch (err) {
    console.error('Claim error:', err);
    return res.status(500).json({ error: 'Failed to claim gift' });
  }
});

app.listen(PORT, () => {
  console.log(`Garden Sim web & API server listening on port ${PORT}`);
});

connectMongo().catch((err) => {
  console.warn('MongoDB not connected yet:', err.message);
});
