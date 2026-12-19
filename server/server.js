require('dotenv').config();

const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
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
const LATEST_VERSION_CODE = Math.max(1, Math.floor(Number(process.env.LATEST_VERSION_CODE || 17)));
const LATEST_VERSION_NAME = (process.env.LATEST_VERSION_NAME || '5.9.0').trim();
const UPDATE_DOWNLOAD_URL = (process.env.UPDATE_DOWNLOAD_URL || '').trim();
const ADMIN_PASSWORD = (process.env.ADMIN_PASSWORD || 'AzukiGardenAdmin2026!').trim();
const ADMIN_SESSION_TTL_MS = 4 * 60 * 60 * 1000;
const ADMIN_LOGIN_WINDOW_MS = 10 * 60 * 1000;
const ADMIN_MAX_FAILED_ATTEMPTS = 8;

const CLOUD_ID_RE = /^GDN-[A-Z0-9]{6}$/;
const ALLOWED_GIFT_TYPES = new Set(['COINS', 'SEEDS', 'COMPOST', 'CROP']);
const ALLOWED_QUALITIES = new Set(['LIGHT', 'NORMAL', 'PLUMP', 'GIANT']);
const MAX_CROP_INDEX = 60;
const MAX_MUTATION_MASK = 34359738367; // 0x7FFFFFFFF (35 mutations)
const MAX_MUTATION_MASK_BIG = 0x7FFFFFFFFn;
const MAX_EVENT_INDEX = 34;
const EVENT_LABELS = [
  'RAINSTORM', 'FROST CHILL', 'GOLDEN SUN', 'HONEY BREEZE', 'STARFALL',
  'BLOOD MOON', 'THUNDER', 'AURORA', 'PRISM RAIN', 'ECLIPSE',
  'MORNING MIST', 'SPORE BLOOM', 'GALE WINDS', 'SAKURA WIND', 'HEAT MIRAGE',
  'BLIZZARD', 'ASH FALL', 'METEOR RAIN', 'SOLAR FLARE', 'VOID RIFT',
  'SUPERNOVA', 'QUANTUM STORM', 'ASTRAL ALIGN', 'CHRONO SURGE', 'HYPERION DAWN',
  'SINGULARITY', 'DIVINE GRACE', 'OMEGA TEMPEST', 'INFINITY SKY', 'GENESIS DAWN',
  'SUPER THUNDER', 'TORNADO', 'SOLAR ERUPTION', 'METEOR IMPACT', 'VOID VORTEX',
];
const CHAT_COOLDOWN_MS = 5000;
const DM_COOLDOWN_MS = 1500;

const adminSessions = new Map();
const adminLoginAttempts = new Map();
const liveState = {
  adminBroadcast: null,
  adminAbuseEvents: [],
  endAllSeq: 0,
};

let db = null;
let playersCol = null;
let giftsCol = null;
let friendsCol = null;
let chatCol = null;
let dmCol = null;
let stateCol = null;

function sanitizeMutationMask(raw) {
  const n = Number(raw || 0);
  if (!Number.isFinite(n) || n <= 0) return 0;
  return Number(BigInt(Math.floor(n)) & MAX_MUTATION_MASK_BIG);
}

function pruneLiveState(nowMs = Date.now()) {
  if (liveState.adminBroadcast && Number(liveState.adminBroadcast.expiresAtMs || 0) <= nowMs) {
    liveState.adminBroadcast = null;
  }
  liveState.adminAbuseEvents = (liveState.adminAbuseEvents || []).filter(
    (ev) => ev && Number(ev.endsAtMs || 0) > nowMs
  );
}

async function persistLiveState() {
  if (!stateCol) return;
  try {
    await stateCol.updateOne(
      { _id: 'global_live_state' },
      {
        $set: {
          adminBroadcast: liveState.adminBroadcast,
          adminAbuseEvents: liveState.adminAbuseEvents,
          endAllSeq: liveState.endAllSeq,
          updatedAt: new Date(),
        },
      },
      { upsert: true }
    );
  } catch (err) {
    console.warn('Live state persist warning:', err.message);
  }
}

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
  return msg.replace(/[\r\n\t<>]/g, ' ').replace(/\s+/g, ' ').trim().slice(0, 400);
}

function extractBearer(req) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) return '';
  return header.slice(7).trim();
}

function verifyAdminPassword(candidate) {
  if (typeof candidate !== 'string' || !ADMIN_PASSWORD) return false;
  const a = crypto.createHash('sha256').update(candidate).digest();
  const b = crypto.createHash('sha256').update(ADMIN_PASSWORD).digest();
  return crypto.timingSafeEqual(a, b);
}

function requireAdmin(req, res, next) {
  const token = extractBearer(req);
  if (!token || token.length < 32) {
    return res.status(401).json({ error: 'Admin authentication required' });
  }
  const now = Date.now();
  for (const [k, v] of adminSessions.entries()) {
    if (!v || v.expiresAt <= now) {
      adminSessions.delete(k);
    }
  }
  const hashed = hashToken(token);
  const session = adminSessions.get(hashed);
  if (!session || session.expiresAt <= now) {
    return res.status(401).json({ error: 'Admin session expired or invalid' });
  }
  session.expiresAt = now + ADMIN_SESSION_TTL_MS;
  req.adminSession = session;
  return next();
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
  if (!names.has('server_state')) await db.createCollection('server_state');

  playersCol = db.collection('players');
  giftsCol = db.collection('gifts');
  friendsCol = db.collection('friends');
  chatCol = db.collection('global_chat');
  dmCol = db.collection('private_messages');
  stateCol = db.collection('server_state');

  await playersCol.createIndex({ cloudId: 1 }, { unique: true });
  await playersCol.createIndex({ 'farmState.level': -1 });
  await playersCol.createIndex({ 'farmState.coins': -1 });
  await playersCol.createIndex({ 'farmState.totalKgHarvested': -1 });
  await giftsCol.createIndex({ recipientCloudId: 1, status: 1, createdAt: -1 });
  await friendsCol.createIndex({ pairKey: 1 }, { unique: true });
  await friendsCol.createIndex({ recipientCloudId: 1, status: 1, updatedAt: -1 });
  await friendsCol.createIndex({ requesterCloudId: 1, status: 1, updatedAt: -1 });
  await chatCol.createIndex({ createdAt: -1 });
  await dmCol.createIndex({ pairKey: 1, createdAt: -1 });

  const savedLive = await stateCol.findOne({ _id: 'global_live_state' });
  if (savedLive) {
    liveState.adminBroadcast = savedLive.adminBroadcast || null;
    liveState.adminAbuseEvents = Array.isArray(savedLive.adminAbuseEvents) ? savedLive.adminAbuseEvents : [];
    liveState.endAllSeq = Number(savedLive.endAllSeq) || 0;
    pruneLiveState(Date.now());
  }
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

function findAllApkFiles() {
  const dirs = [
    path.join(__dirname, 'app'),
    path.join(__dirname, '..', 'app'),
  ];
  const seen = new Set();
  const files = [];

  for (const dir of dirs) {
    let entries;
    try {
      entries = fs.readdirSync(dir, { withFileTypes: true });
    } catch (_) {
      continue;
    }
    for (const ent of entries) {
      if (!ent.name || ent.name.startsWith('.')) continue;
      if (!/\.apk$/i.test(ent.name)) continue;
      const fullPath = path.join(dir, ent.name);
      try {
        const real = fs.realpathSync(fullPath);
        if (seen.has(real)) continue;
        const stat = fs.statSync(real);
        if (stat.isFile() && stat.size > 0) {
          seen.add(real);
          files.push({ path: real, fileName: ent.name, stat });
        }
      } catch (_) {
        // Ignore unreadable entries
      }
    }
  }
  return files;
}

let cachedReleaseState = {
  signature: '',
  hasApk: false,
  apkPath: null,
  apkStat: null,
  versionCode: 0,
  versionName: '',
  packageName: '',
  appName: '',
  minSdkVersion: null,
  targetSdkVersion: null,
  sha256: '',
  iconMime: '',
  iconBytes: null,
  releaseCount: 0,
  parsedFromApk: false,
};

function readApkZipIndex(apkBuf) {
  const minEocd = Math.max(0, apkBuf.length - 65558);
  let eocdOffset = -1;
  for (let i = apkBuf.length - 22; i >= minEocd; i--) {
    if (apkBuf.readUInt32LE(i) === 0x06054b50) {
      eocdOffset = i;
      break;
    }
  }
  if (eocdOffset < 0) return null;

  const cdEntries = apkBuf.readUInt16LE(eocdOffset + 10);
  const cdOffset = apkBuf.readUInt32LE(eocdOffset + 16);
  let ptr = cdOffset;
  const map = new Map();

  for (let idx = 0; idx < cdEntries && ptr + 46 <= apkBuf.length; idx++) {
    if (apkBuf.readUInt32LE(ptr) !== 0x02014b50) break;
    const method = apkBuf.readUInt16LE(ptr + 10);
    const compSize = apkBuf.readUInt32LE(ptr + 20);
    const uncompSize = apkBuf.readUInt32LE(ptr + 24);
    const nameLen = apkBuf.readUInt16LE(ptr + 28);
    const extraLen = apkBuf.readUInt16LE(ptr + 30);
    const commentLen = apkBuf.readUInt16LE(ptr + 32);
    const localHeaderOffset = apkBuf.readUInt32LE(ptr + 42);
    const fileName = apkBuf.toString('utf8', ptr + 46, ptr + 46 + nameLen);
    ptr += 46 + nameLen + extraLen + commentLen;
    map.set(fileName, { fileName, method, compSize, uncompSize, localHeaderOffset });
  }
  return map;
}

function extractZipEntry(apkBuf, entry) {
  if (!entry) return null;
  const off = entry.localHeaderOffset;
  if (off + 30 > apkBuf.length || apkBuf.readUInt32LE(off) !== 0x04034b50) {
    return null;
  }
  const lhNameLen = apkBuf.readUInt16LE(off + 26);
  const lhExtraLen = apkBuf.readUInt16LE(off + 28);
  const dataStart = off + 30 + lhNameLen + lhExtraLen;
  if (dataStart + entry.compSize > apkBuf.length) return null;
  const slice = apkBuf.subarray(dataStart, dataStart + entry.compSize);
  if (entry.method === 0) return Buffer.from(slice);
  if (entry.method === 8) return zlib.inflateRawSync(slice);
  return null;
}

function parseStringPool(buf, pos) {
  if (!buf || pos + 28 > buf.length) return [];
  const headerSize = buf.readUInt16LE(pos + 2);
  const chunkSize = buf.readUInt32LE(pos + 4);
  const stringCount = buf.readUInt32LE(pos + 8);
  const flags = buf.readUInt32LE(pos + 16);
  const isUtf8 = (flags & (1 << 8)) !== 0;
  const stringsStart = buf.readUInt32LE(pos + 20);
  const offsetsBase = pos + headerSize;
  const limit = Math.min(buf.length, pos + chunkSize);
  const strings = [];

  for (let i = 0; i < stringCount && offsetsBase + (i + 1) * 4 <= limit; i++) {
    let sOff = pos + stringsStart + buf.readUInt32LE(offsetsBase + i * 4);
    if (sOff >= limit) {
      strings.push('');
      continue;
    }
    if (isUtf8) {
      if (sOff < limit && (buf[sOff++] & 0x80) !== 0) {
        sOff++;
      }
      if (sOff >= limit) {
        strings.push('');
        continue;
      }
      let byteLen = buf[sOff++];
      if ((byteLen & 0x80) !== 0 && sOff < limit) {
        byteLen = ((byteLen & 0x7f) << 8) | buf[sOff++];
      }
      const end = Math.min(limit, sOff + byteLen);
      strings.push(buf.toString('utf8', sOff, end));
    } else {
      if (sOff + 2 > limit) {
        strings.push('');
        continue;
      }
      let charLen = buf.readUInt16LE(sOff);
      sOff += 2;
      if ((charLen & 0x8000) !== 0 && sOff + 2 <= limit) {
        charLen = ((charLen & 0x7fff) << 16) | buf.readUInt16LE(sOff);
        sOff += 2;
      }
      const end = Math.min(limit, sOff + charLen * 2);
      strings.push(buf.toString('utf16le', sOff, end));
    }
  }
  return strings;
}

function parseResourcesArsc(arscBuf) {
  const resMap = new Map();
  if (!arscBuf || arscBuf.length < 12) return resMap;
  if (arscBuf.readUInt16LE(0) !== 0x0002) return resMap;
  const rootHeaderSize = arscBuf.readUInt16LE(2);
  let pos = rootHeaderSize;
  let globalStrings = [];

  while (pos + 8 <= arscBuf.length) {
    const type = arscBuf.readUInt16LE(pos);
    const headerSize = arscBuf.readUInt16LE(pos + 2);
    const chunkSize = arscBuf.readUInt32LE(pos + 4);
    if (chunkSize < 8 || pos + chunkSize > arscBuf.length) break;

    if (type === 0x0001 && globalStrings.length === 0) {
      globalStrings = parseStringPool(arscBuf, pos);
    } else if (type === 0x0200 && pos + headerSize <= arscBuf.length) {
      const pkgId = arscBuf.readUInt32LE(pos + 8) & 0xff;
      let subPos = pos + headerSize;
      const pkgEnd = pos + chunkSize;

      while (subPos + 8 <= pkgEnd) {
        const subType = arscBuf.readUInt16LE(subPos);
        const subHeaderSize = arscBuf.readUInt16LE(subPos + 2);
        const subChunkSize = arscBuf.readUInt32LE(subPos + 4);
        if (subChunkSize < 8 || subPos + subChunkSize > pkgEnd) break;

        if (subType === 0x0201 && subPos + 24 <= pkgEnd) {
          const typeId = arscBuf[subPos + 8];
          const entryCount = arscBuf.readUInt32LE(subPos + 12);
          const entriesStart = arscBuf.readUInt32LE(subPos + 16);
          const configSize = arscBuf.readUInt32LE(subPos + 20);
          const density = configSize >= 16 && subPos + 36 <= pkgEnd
            ? arscBuf.readUInt16LE(subPos + 34)
            : 0;
          const locale = configSize >= 12 && subPos + 32 <= pkgEnd
            ? arscBuf.readUInt32LE(subPos + 28)
            : 0;
          const offsetsBase = subPos + subHeaderSize;
          const subEnd = subPos + subChunkSize;

          for (let idx = 0; idx < entryCount && offsetsBase + (idx + 1) * 4 <= subEnd; idx++) {
            const entryOff = arscBuf.readInt32LE(offsetsBase + idx * 4);
            if (entryOff < 0) continue;
            const entryPos = subPos + entriesStart + entryOff;
            if (entryPos + 8 > subEnd) continue;
            const entrySize = arscBuf.readUInt16LE(entryPos);
            const entryFlags = arscBuf.readUInt16LE(entryPos + 2);
            if ((entryFlags & 0x0001) !== 0) continue; // Skip complex bag entries
            const valPos = entryPos + entrySize;
            if (valPos + 8 > subEnd) continue;
            const valType = arscBuf[valPos + 3];
            const valData = arscBuf.readInt32LE(valPos + 4);
            if (valType === 0x03 && valData >= 0 && valData < globalStrings.length) {
              const resId = ((pkgId << 24) | (typeId << 16) | idx) >>> 0;
              if (!resMap.has(resId)) resMap.set(resId, []);
              resMap.get(resId).push({ density, locale, value: globalStrings[valData] });
            }
          }
        }
        subPos += subChunkSize;
      }
    }
    pos += chunkSize;
  }
  return resMap;
}

function parseAxmlManifestDetails(axmlBuf) {
  if (!axmlBuf || axmlBuf.length < 16) return null;
  if (axmlBuf.readUInt16LE(0) !== 0x0003) return null;
  const rootHeaderSize = axmlBuf.readUInt16LE(2);
  let pos = rootHeaderSize;
  let strings = [];
  let versionCode = null;
  let versionName = '';
  let packageName = '';
  let minSdkVersion = null;
  let targetSdkVersion = null;
  let appLabelStr = '';
  let appLabelResId = 0;
  let iconResId = 0;
  let roundIconResId = 0;
  let iconStr = '';

  while (pos + 8 <= axmlBuf.length) {
    const type = axmlBuf.readUInt16LE(pos);
    const headerSize = axmlBuf.readUInt16LE(pos + 2);
    const chunkSize = axmlBuf.readUInt32LE(pos + 4);
    if (chunkSize < 8 || pos + chunkSize > axmlBuf.length) break;

    if (type === 0x0001) {
      strings = parseStringPool(axmlBuf, pos);
    } else if (type === 0x0102 && pos + headerSize + 14 <= axmlBuf.length) {
      const attrExt = pos + headerSize;
      const elemNameIdx = axmlBuf.readInt32LE(attrExt + 4);
      const elemName = elemNameIdx >= 0 && elemNameIdx < strings.length ? strings[elemNameIdx] : '';
      const attrStart = axmlBuf.readUInt16LE(attrExt + 8);
      const attrSize = axmlBuf.readUInt16LE(attrExt + 10) || 20;
      const attrCount = axmlBuf.readUInt16LE(attrExt + 12);
      const attrsBase = attrExt + attrStart;

      for (let k = 0; k < attrCount && attrsBase + (k + 1) * attrSize <= pos + chunkSize; k++) {
        const a = attrsBase + k * attrSize;
        const attrNameIdx = axmlBuf.readInt32LE(a + 4);
        const rawStrIdx = axmlBuf.readInt32LE(a + 8);
        const dataType = axmlBuf[a + 15];
        const data = axmlBuf.readInt32LE(a + 16);
        const attrName = attrNameIdx >= 0 && attrNameIdx < strings.length ? strings[attrNameIdx] : '';
        const strVal = (dataType === 0x03 && data >= 0 && data < strings.length)
          ? strings[data].trim()
          : (rawStrIdx >= 0 && rawStrIdx < strings.length ? strings[rawStrIdx].trim() : '');

        if (elemName === 'manifest') {
          if (attrName === 'versionCode' && (dataType === 0x10 || dataType === 0x11)) {
            const code = data >>> 0;
            if (code > 0) versionCode = code;
          } else if (attrName === 'versionName' && strVal) {
            versionName = strVal;
          } else if (attrName === 'package' && strVal) {
            packageName = strVal;
          }
        } else if (elemName === 'uses-sdk') {
          if (attrName === 'minSdkVersion' && (dataType === 0x10 || dataType === 0x11)) {
            minSdkVersion = data >>> 0;
          } else if (attrName === 'targetSdkVersion' && (dataType === 0x10 || dataType === 0x11)) {
            targetSdkVersion = data >>> 0;
          }
        } else if (elemName === 'application') {
          if (attrName === 'label') {
            if (dataType === 0x01 && data !== 0) {
              appLabelResId = data >>> 0;
            } else if (strVal) {
              appLabelStr = strVal;
            }
          } else if (attrName === 'icon') {
            if (dataType === 0x01 && data !== 0) {
              iconResId = data >>> 0;
            } else if (strVal) {
              iconStr = strVal;
            }
          } else if (attrName === 'roundIcon' && dataType === 0x01 && data !== 0) {
            roundIconResId = data >>> 0;
          }
        }
      }
    }

    pos += chunkSize;
  }

  return {
    versionCode,
    versionName,
    packageName,
    minSdkVersion,
    targetSdkVersion,
    appLabelStr,
    appLabelResId,
    iconResId,
    roundIconResId,
    iconStr,
  };
}

function scoreIconPath(filePath, density) {
  let score = Number(density || 0);
  const lower = String(filePath || '').toLowerCase();
  if (lower.endsWith('.png')) score += 5000;
  else if (lower.endsWith('.webp')) score += 4500;
  else if (lower.endsWith('.jpg') || lower.endsWith('.jpeg')) score += 4000;
  else return -1;

  if (lower.includes('xxxhdpi')) score += 640;
  else if (lower.includes('xxhdpi')) score += 480;
  else if (lower.includes('xhdpi')) score += 320;
  else if (lower.includes('hdpi')) score += 240;
  else if (lower.includes('mdpi')) score += 160;
  else if (lower.includes('ldpi')) score += 120;

  if (lower.includes('ic_launcher_round')) score += 40;
  else if (lower.includes('ic_launcher')) score += 60;
  return score;
}

function mimeFromImagePath(filePath) {
  const lower = String(filePath || '').toLowerCase();
  if (lower.endsWith('.png')) return 'image/png';
  if (lower.endsWith('.webp')) return 'image/webp';
  if (lower.endsWith('.jpg') || lower.endsWith('.jpeg')) return 'image/jpeg';
  return 'application/octet-stream';
}

function extractAxmlResIds(axmlBuf) {
  const ids = [];
  if (!axmlBuf || axmlBuf.length < 16 || axmlBuf.readUInt16LE(0) !== 0x0003) return ids;
  let pos = axmlBuf.readUInt16LE(2);
  while (pos + 8 <= axmlBuf.length) {
    const type = axmlBuf.readUInt16LE(pos);
    const headerSize = axmlBuf.readUInt16LE(pos + 2);
    const chunkSize = axmlBuf.readUInt32LE(pos + 4);
    if (chunkSize < 8 || pos + chunkSize > axmlBuf.length) break;
    if (type === 0x0102 && pos + headerSize + 14 <= axmlBuf.length) {
      const attrExt = pos + headerSize;
      const attrStart = axmlBuf.readUInt16LE(attrExt + 8);
      const attrSize = axmlBuf.readUInt16LE(attrExt + 10) || 20;
      const attrCount = axmlBuf.readUInt16LE(attrExt + 12);
      const attrsBase = attrExt + attrStart;
      for (let k = 0; k < attrCount && attrsBase + (k + 1) * attrSize <= pos + chunkSize; k++) {
        const a = attrsBase + k * attrSize;
        if (axmlBuf[a + 15] === 0x01) {
          const id = axmlBuf.readInt32LE(a + 16) >>> 0;
          if (id) ids.push(id);
        }
      }
    }
    pos += chunkSize;
  }
  return ids;
}

function parseApkMetadata(apkFile, includeExtras) {
  const apkBuf = fs.readFileSync(apkFile.path);
  const zipIndex = readApkZipIndex(apkBuf);
  if (!zipIndex) return null;

  const manifestEntry = zipIndex.get('AndroidManifest.xml');
  const manifestBuf = extractZipEntry(apkBuf, manifestEntry);
  if (!manifestBuf) return null;

  const manifest = parseAxmlManifestDetails(manifestBuf);
  if (!manifest) return null;

  const result = {
    path: apkFile.path,
    fileName: apkFile.fileName,
    stat: apkFile.stat,
    versionCode: manifest.versionCode,
    versionName: manifest.versionName || '',
    packageName: manifest.packageName || '',
    minSdkVersion: manifest.minSdkVersion,
    targetSdkVersion: manifest.targetSdkVersion,
    appName: manifest.appLabelStr || '',
    sha256: '',
    iconMime: '',
    iconBytes: null,
  };

  if (!includeExtras) {
    return result;
  }

  result.sha256 = crypto.createHash('sha256').update(apkBuf).digest('hex');

  let resMap = null;
  const arscEntry = zipIndex.get('resources.arsc');
  if (arscEntry) {
    try {
      const arscBuf = extractZipEntry(apkBuf, arscEntry);
      if (arscBuf) resMap = parseResourcesArsc(arscBuf);
    } catch (err) {
      console.warn('Failed to parse resources.arsc:', err.message);
    }
  }

  if (!result.appName && manifest.appLabelResId && resMap && resMap.has(manifest.appLabelResId)) {
    const labelHits = resMap.get(manifest.appLabelResId).filter((h) => h.value && h.value.trim().length > 0);
    const defaultHit = labelHits.find((h) => h.locale === 0) || labelHits[0];
    if (defaultHit) result.appName = defaultHit.value.trim();
  }

  const iconCandidates = [];
  const considerPath = (filePath, density, bonus) => {
    if (!filePath || !zipIndex.has(filePath)) return;
    const score = scoreIconPath(filePath, density);
    if (score > 0) iconCandidates.push({ filePath, score: score + bonus });
  };

  if (manifest.iconStr) {
    considerPath(manifest.iconStr, 0, 1000);
  }

  const resIconIds = [];
  if (manifest.iconResId) resIconIds.push({ id: manifest.iconResId, bonus: 1000 });
  if (manifest.roundIconResId) resIconIds.push({ id: manifest.roundIconResId, bonus: 900 });

  if (resMap) {
    for (const item of resIconIds) {
      const entries = resMap.get(item.id) || [];
      for (const hit of entries) {
        if (/\.(png|webp|jpe?g)$/i.test(hit.value)) {
          considerPath(hit.value, hit.density, item.bonus);
        } else if (/\.xml$/i.test(hit.value) && zipIndex.has(hit.value)) {
          try {
            const xmlBuf = extractZipEntry(apkBuf, zipIndex.get(hit.value));
            for (const subId of extractAxmlResIds(xmlBuf)) {
              for (const subHit of (resMap.get(subId) || [])) {
                considerPath(subHit.value, subHit.density, 300);
              }
            }
          } catch (_) {
            // Ignore unparseable adaptive icon XML
          }
        }
      }
    }
  }

  if (iconCandidates.length === 0) {
    for (const [entryName] of zipIndex.entries()) {
      if (/^res\/(mipmap|drawable)[^/]*\/ic_launcher[^/]*\.(png|webp|jpe?g)$/i.test(entryName)) {
        considerPath(entryName, 0, 100);
      } else if (/^res\/drawable[^/]*\/.*(icon|launcher|logo).*\.(png|webp|jpe?g)$/i.test(entryName)) {
        considerPath(entryName, 0, 10);
      }
    }
  }

  if (iconCandidates.length > 0) {
    iconCandidates.sort((a, b) => b.score - a.score);
    const bestIcon = iconCandidates[0];
    try {
      const imgBuf = extractZipEntry(apkBuf, zipIndex.get(bestIcon.filePath));
      if (imgBuf && imgBuf.length > 0) {
        result.iconBytes = imgBuf;
        result.iconMime = mimeFromImagePath(bestIcon.filePath);
      }
    } catch (err) {
      console.warn('Failed to extract APK icon:', err.message);
    }
  }

  return result;
}

function parseFlexVersion(raw) {
  if (typeof raw !== 'string') return null;
  const clean = raw.trim().replace(/^v/i, '');
  if (!clean) return null;
  const m = clean.match(/^(\d+(?:\.\d+)*)(.*)$/);
  if (!m) return null;
  return {
    nums: m[1].split('.').map((n) => Number(n)),
    pre: m[2].trim(),
  };
}

function compareApkReleases(a, b) {
  const va = parseFlexVersion(a.versionName);
  const vb = parseFlexVersion(b.versionName);
  if (va && vb) {
    const len = Math.max(va.nums.length, vb.nums.length);
    for (let i = 0; i < len; i++) {
      const na = va.nums[i] || 0;
      const nb = vb.nums[i] || 0;
      if (na !== nb) return na - nb;
    }
    if (Boolean(va.pre) !== Boolean(vb.pre)) {
      return va.pre ? -1 : 1;
    }
  } else if (va || vb) {
    return va ? 1 : -1;
  }

  const codeDiff = (Number(a.versionCode) || 0) - (Number(b.versionCode) || 0);
  if (codeDiff !== 0) return codeDiff;

  return (a.stat ? a.stat.mtimeMs : 0) - (b.stat ? b.stat.mtimeMs : 0);
}

function getReleaseState() {
  const apkFiles = findAllApkFiles();
  if (apkFiles.length === 0) {
    cachedReleaseState = {
      signature: '',
      hasApk: false,
      apkPath: null,
      apkStat: null,
      versionCode: 0,
      versionName: '',
      packageName: '',
      appName: '',
      minSdkVersion: null,
      targetSdkVersion: null,
      sha256: '',
      iconMime: '',
      iconBytes: null,
      releaseCount: 0,
      parsedFromApk: false,
    };
    return { ...cachedReleaseState, source: 'none' };
  }

  const signature = apkFiles
    .map((f) => `${f.path}:${f.stat.mtimeMs}:${f.stat.size}`)
    .sort()
    .join('|');

  if (cachedReleaseState.signature !== signature) {
    const parsedCandidates = [];
    for (const file of apkFiles) {
      try {
        const meta = parseApkMetadata(file, false);
        if (meta) {
          parsedCandidates.push(meta);
        } else {
          parsedCandidates.push({
            path: file.path,
            fileName: file.fileName,
            stat: file.stat,
            versionCode: null,
            versionName: '',
          });
        }
      } catch (err) {
        console.warn(`Failed to inspect APK "${file.fileName}":`, err.message);
        parsedCandidates.push({
          path: file.path,
          fileName: file.fileName,
          stat: file.stat,
          versionCode: null,
          versionName: '',
        });
      }
    }

    parsedCandidates.sort((a, b) => compareApkReleases(b, a));
    const winner = parsedCandidates[0];
    let fullMeta = winner;
    try {
      const rich = parseApkMetadata({ path: winner.path, fileName: winner.fileName, stat: winner.stat }, true);
      if (rich) fullMeta = rich;
    } catch (err) {
      console.warn('Failed to parse full metadata for winning APK:', err.message);
    }

    const hasParsed = Boolean(fullMeta && (fullMeta.versionCode || fullMeta.versionName));
    const finalCode = fullMeta && fullMeta.versionCode ? fullMeta.versionCode : LATEST_VERSION_CODE;
    const finalName = fullMeta && fullMeta.versionName ? fullMeta.versionName : LATEST_VERSION_NAME;

    cachedReleaseState = {
      signature,
      hasApk: true,
      apkPath: winner.path,
      apkStat: winner.stat,
      versionCode: finalCode,
      versionName: finalName,
      packageName: (fullMeta && fullMeta.packageName) || '',
      appName: (fullMeta && fullMeta.appName) || path.basename(winner.fileName, path.extname(winner.fileName)),
      minSdkVersion: fullMeta && fullMeta.minSdkVersion ? fullMeta.minSdkVersion : null,
      targetSdkVersion: fullMeta && fullMeta.targetSdkVersion ? fullMeta.targetSdkVersion : null,
      sha256: (fullMeta && fullMeta.sha256) || '',
      iconMime: (fullMeta && fullMeta.iconMime) || '',
      iconBytes: (fullMeta && fullMeta.iconBytes) || null,
      releaseCount: apkFiles.length,
      parsedFromApk: hasParsed,
    };

    console.log(
      `[APK Release] Selected "${winner.fileName}" (of ${apkFiles.length}) -> ${cachedReleaseState.appName} (${cachedReleaseState.packageName || 'unknown'}) v${cachedReleaseState.versionName} (code ${cachedReleaseState.versionCode})`
    );
  }

  return {
    ...cachedReleaseState,
    source: cachedReleaseState.parsedFromApk ? 'apk' : 'fallback',
  };
}

app.get('/', (req, res) => {
  res.sendFile(path.join(__dirname, 'public', 'index.html'));
});

app.get('/api/download-info', (req, res) => {
  const release = getReleaseState();
  if (!release.hasApk) {
    return res.json({
      available: false,
      appFound: false,
      sizeBytes: 0,
      updatedAt: null,
      latestVersionCode: 0,
      latestVersionName: '',
      packageName: '',
      appName: '',
      minSdkVersion: null,
      targetSdkVersion: null,
      sha256: '',
      hasIcon: false,
      iconUrl: null,
      downloadUrl: '/download',
      releaseCount: 0,
      versionSource: 'none',
    });
  }
  const hasIcon = Boolean(release.iconBytes && release.iconBytes.length > 0);
  const iconTag = `${release.versionCode || 0}-${Math.floor(release.apkStat.mtimeMs)}`;
  return res.json({
    available: true,
    appFound: true,
    appName: release.appName || 'Android App',
    packageName: release.packageName || '',
    sizeBytes: release.apkStat.size,
    updatedAt: release.apkStat.mtime.toISOString(),
    latestVersionCode: release.versionCode,
    latestVersionName: release.versionName,
    minSdkVersion: release.minSdkVersion,
    targetSdkVersion: release.targetSdkVersion,
    sha256: release.sha256 || '',
    hasIcon,
    iconUrl: hasIcon ? `/api/app-icon?v=${encodeURIComponent(iconTag)}` : null,
    downloadUrl: '/download',
    releaseCount: release.releaseCount,
    versionSource: release.source,
  });
});

app.get('/api/app-icon', (req, res) => {
  const release = getReleaseState();
  if (!release.hasApk || !release.iconBytes || release.iconBytes.length === 0) {
    return res.status(404).type('text/plain').send('App icon not found');
  }
  res.setHeader('Content-Type', release.iconMime || 'image/png');
  res.setHeader('Cache-Control', 'public, max-age=300');
  return res.send(release.iconBytes);
});

function handleApkDownload(req, res) {
  const release = getReleaseState();
  if (!release.hasApk || !release.apkPath) {
    return res.status(404).type('text/plain').send('App not found.');
  }
  res.setHeader('Content-Type', 'application/vnd.android.package-archive');
  res.setHeader('Content-Disposition', 'attachment; filename="download.apk"');
  return res.sendFile(release.apkPath);
}

app.get('/app/game.apk', handleApkDownload);
app.get('/download', handleApkDownload);
app.get('/download/game.apk', handleApkDownload);

function resolveDownloadUrl() {
  if (UPDATE_DOWNLOAD_URL && /^https?:\/\//i.test(UPDATE_DOWNLOAD_URL)) {
    return UPDATE_DOWNLOAD_URL;
  }
  return '/download';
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
  const release = getReleaseState();
  const parsed = Number(rawClientCode);
  const hasCode = Number.isFinite(parsed) && parsed > 0;
  const clientVersionName = typeof rawClientName === 'string' ? rawClientName.trim().slice(0, 24) : '';

  if (!release.hasApk) {
    return {
      hasApk: false,
      latestVersionCode: 0,
      latestVersionName: '',
      clientVersionCode: hasCode ? Math.floor(parsed) : 0,
      clientVersionName,
      outdated: false,
      message: 'No APK release on server; update check ignored.',
      downloadUrl: resolveDownloadUrl(),
    };
  }

  const clientVersionCode = hasCode ? Math.floor(parsed) : release.versionCode;
  const nameCmp = compareVersionNames(clientVersionName, release.versionName);
  const outdated = nameCmp !== null
    ? (nameCmp < 0)
    : (hasCode && clientVersionCode < release.versionCode);
  return {
    hasApk: true,
    latestVersionCode: release.versionCode,
    latestVersionName: release.versionName,
    clientVersionCode,
    clientVersionName,
    outdated,
    message: outdated
      ? 'Your game version is outdated. Please update it.'
      : `You are up to date (v${release.versionName}).`,
    downloadUrl: resolveDownloadUrl(),
  };
}

function attachUpdateCheck(req, payload) {
  const release = getReleaseState();
  if (!release.hasApk) {
    return payload;
  }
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
  const release = getReleaseState();
  res.json({
    ok: Boolean(playersCol && giftsCol && friendsCol && chatCol && dmCol),
    service: 'garden-sim-mongodb',
    database: DB_NAME,
    hasApk: release.hasApk,
    latestVersionCode: release.versionCode,
    latestVersionName: release.versionName,
    packageName: release.packageName,
    appName: release.appName,
    versionSource: release.source,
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
 * Global Leaderboard (Top 20) ranked by Level, Coins, or Total Weight Harvested (kg).
 */
app.get('/api/leaderboard', requireDb, async (req, res) => {
  try {
    const rawSort = String(req.query.sort || 'level').trim().toLowerCase();
    const rawLimit = Number(req.query.limit || 20);
    const limit = Math.max(1, Math.min(20, Number.isFinite(rawLimit) ? Math.floor(rawLimit) : 20));
    let sortSpec = { 'farmState.level': -1, 'farmState.coins': -1, 'farmState.totalKgHarvested': -1 };
    let sortMode = 'level';
    if (rawSort === 'coin' || rawSort === 'coins') {
      sortSpec = { 'farmState.coins': -1, 'farmState.level': -1, 'farmState.totalKgHarvested': -1 };
      sortMode = 'coins';
    } else if (rawSort === 'kg' || rawSort === 'weight') {
      sortSpec = { 'farmState.totalKgHarvested': -1, 'farmState.level': -1, 'farmState.coins': -1 };
      sortMode = 'kg';
    }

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
      .sort(sortSpec)
      .limit(limit)
      .toArray();

    return res.json(attachUpdateCheck(req, {
      ok: true,
      sortMode,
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

      const cropIndex = Math.max(0, Math.min(MAX_CROP_INDEX, Math.floor(Number(raw.cropIndex || 0))));
      const rawWeight = Number(raw.weightKg ?? 0.5);
      const weightKg = Number.isFinite(rawWeight)
        ? Math.max(0.1, Math.min(500, Math.round(rawWeight * 100) / 100))
        : 0.5;
      const quality = typeof raw.quality === 'string' && ALLOWED_QUALITIES.has(raw.quality.toUpperCase())
        ? raw.quality.toUpperCase()
        : 'NORMAL';
      const mutationsMask = giftType === 'CROP'
        ? sanitizeMutationMask(raw.mutationsMask)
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

/**
 * Admin authentication endpoint (verifies password against server-side ADMIN_PASSWORD).
 */
app.post('/api/admin/login', (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const ip = String(req.ip || req.socket?.remoteAddress || 'unknown');
    const now = Date.now();
    const rec = adminLoginAttempts.get(ip);
    if (rec && rec.resetAt > now && rec.count >= ADMIN_MAX_FAILED_ATTEMPTS) {
      const waitSec = Math.max(1, Math.ceil((rec.resetAt - now) / 1000));
      return res.status(429).json({ error: `Too many failed attempts. Try again in ${waitSec}s.` });
    }

    const password = typeof body.password === 'string' ? body.password : '';
    if (!verifyAdminPassword(password)) {
      const nextCount = rec && rec.resetAt > now ? rec.count + 1 : 1;
      adminLoginAttempts.set(ip, {
        count: nextCount,
        resetAt: rec && rec.resetAt > now ? rec.resetAt : now + ADMIN_LOGIN_WINDOW_MS,
      });
      return res.status(401).json({ error: 'Incorrect admin password' });
    }

    adminLoginAttempts.delete(ip);
    const token = crypto.randomBytes(32).toString('hex');
    const expiresAt = now + ADMIN_SESSION_TTL_MS;
    adminSessions.set(hashToken(token), { createdAt: now, expiresAt, ip });

    return res.json({
      ok: true,
      token,
      expiresAtMs: expiresAt,
    });
  } catch (err) {
    console.error('Admin login error:', err);
    return res.status(500).json({ error: 'Admin login failed' });
  }
});

app.post('/api/admin/logout', (req, res) => {
  const token = extractBearer(req);
  if (token) {
    adminSessions.delete(hashToken(token));
  }
  return res.json({ ok: true });
});

app.get('/api/admin/session', requireAdmin, (req, res) => {
  const token = extractBearer(req);
  const sess = token ? adminSessions.get(hashToken(token)) : null;
  return res.json({
    ok: true,
    expiresAtMs: sess ? sess.expiresAt : (Date.now() + ADMIN_SESSION_TTL_MS),
  });
});

/**
 * List registered players for Admin picker (optional ?q= search).
 */
app.get('/api/admin/players', requireAdmin, requireDb, async (req, res) => {
  try {
    const rawQ = typeof req.query.q === 'string'
      ? req.query.q.replace(/[^\w\s.\-!]/g, '').trim().slice(0, 20)
      : '';
    const filter = {};
    if (rawQ.length > 0) {
      const rx = new RegExp(escapeRegex(rawQ), 'i');
      filter.$or = [{ cloudId: rx }, { displayName: rx }];
    }

    const docs = await playersCol
      .find(filter, {
        projection: {
          _id: 0,
          cloudId: 1,
          displayName: 1,
          lastSeenAt: 1,
          'farmState.level': 1,
          'farmState.coins': 1,
          'farmState.totalKgHarvested': 1,
          'farmState.plotCount': 1,
        },
      })
      .sort({ lastSeenAt: -1 })
      .limit(50)
      .toArray();

    return res.json({
      ok: true,
      players: docs.map((p) => ({
        cloudId: p.cloudId,
        displayName: p.displayName || 'Gardener',
        level: p.farmState && Number(p.farmState.level) ? Number(p.farmState.level) : 1,
        coins: p.farmState && Number.isFinite(Number(p.farmState.coins)) ? Number(p.farmState.coins) : 0,
        totalKg: p.farmState && Number.isFinite(Number(p.farmState.totalKgHarvested))
          ? Number(p.farmState.totalKgHarvested) : 0,
        plotCount: p.farmState && Number(p.farmState.plotCount) ? Number(p.farmState.plotCount) : 12,
        lastSeenAtMs: p.lastSeenAt ? new Date(p.lastSeenAt).getTime() : 0,
      })),
    });
  } catch (err) {
    console.error('Admin players error:', err);
    return res.status(500).json({ error: 'Failed to load players' });
  }
});

/**
 * Admin Gift Dispatch: send customized-weight/multi-mutated crops, huge coins, or Limited Seeds.
 */
app.post('/api/admin/gift', requireAdmin, requireDb, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const recipientCloudId = typeof body.recipientCloudId === 'string'
      ? body.recipientCloudId.trim().toUpperCase()
      : '';
    if (!CLOUD_ID_RE.test(recipientCloudId)) {
      return res.status(400).json({ error: 'Recipient Cloud ID must match GDN-XXXXXX' });
    }

    const recipient = await playersCol.findOne(
      { cloudId: recipientCloudId },
      { projection: { _id: 0, cloudId: 1, displayName: 1 } }
    );
    if (!recipient) {
      return res.status(404).json({ error: 'Recipient Cloud ID not found — ask player to Sync once first' });
    }

    const giftType = typeof body.giftType === 'string' ? body.giftType.trim().toUpperCase() : '';
    if (!ALLOWED_GIFT_TYPES.has(giftType)) {
      return res.status(400).json({ error: 'Unsupported giftType' });
    }

    const rawAmount = Number(body.amount ?? 1);
    if (!Number.isFinite(rawAmount) || rawAmount < 1) {
      return res.status(400).json({ error: 'Amount must be at least 1' });
    }

    const amount = giftType === 'COINS'
      ? Math.min(1e300, Math.floor(rawAmount))
      : (giftType === 'CROP' ? 1 : Math.max(1, Math.min(999999, Math.floor(rawAmount))));

    const cropIndex = Math.max(0, Math.min(MAX_CROP_INDEX, Math.floor(Number(body.cropIndex || 0))));
    const rawWeight = Number(body.weightKg ?? 10.0);
    const weightKg = Number.isFinite(rawWeight)
      ? Math.max(0.1, Math.min(1000000, Math.round(rawWeight * 100) / 100))
      : 10.0;
    const quality = typeof body.quality === 'string' && ALLOWED_QUALITIES.has(body.quality.toUpperCase())
      ? body.quality.toUpperCase()
      : 'GIANT';
    const mutationsMask = giftType === 'CROP'
      ? sanitizeMutationMask(body.mutationsMask)
      : 0;
    const msg = sanitizeMessage(body.message) || 'Admin Gift';

    const doc = {
      senderCloudId: 'ADMIN',
      senderDisplayName: 'ADMIN',
      recipientCloudId,
      giftType,
      cropIndex,
      amount,
      weightKg,
      quality,
      mutationsMask,
      message: msg,
      status: 'PENDING',
      createdAt: new Date(),
    };

    const result = await giftsCol.insertOne(doc);
    return res.json({
      ok: true,
      giftId: result.insertedId.toString(),
      recipientCloudId,
      recipientDisplayName: recipient.displayName || 'Gardener',
      giftType,
      cropIndex,
      amount,
      weightKg,
      quality,
      mutationsMask,
    });
  } catch (err) {
    console.error('Admin gift error:', err);
    return res.status(500).json({ error: 'Failed to send admin gift' });
  }
});

/**
 * Poll compact on-screen Admin Global Chat + Admin Abuse live events across all players.
 */
app.get('/api/live-state', (req, res) => {
  const nowMs = Date.now();
  pruneLiveState(nowMs);
  return res.json(attachUpdateCheck(req, {
    ok: true,
    serverNowMs: nowMs,
    endAllSeq: liveState.endAllSeq,
    adminBroadcast: liveState.adminBroadcast,
    adminAbuseEvents: liveState.adminAbuseEvents,
  }));
});

/**
 * Broadcast a compact global on-screen message (e.g. "Dan: <message>") to all active players.
 */
app.post('/api/admin/chat', requireAdmin, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const rawSender = typeof body.senderName === 'string' ? body.senderName : 'Dan';
    const senderName = rawSender.replace(/[^\w\s.\-!]/g, '').trim().slice(0, 16) || 'Dan';
    const message = sanitizeChatMessage(body.message).slice(0, 140);
    if (!message) {
      return res.status(400).json({ error: 'Broadcast message cannot be empty' });
    }
    const rawDur = Number(body.durationSec ?? 45);
    const durationSec = Number.isFinite(rawDur) ? Math.max(5, Math.min(3600, Math.floor(rawDur))) : 45;
    const nowMs = Date.now();
    const broadcast = {
      id: 'bcast_' + nowMs + '_' + crypto.randomBytes(3).toString('hex'),
      senderName,
      message,
      createdAtMs: nowMs,
      expiresAtMs: nowMs + durationSec * 1000,
    };
    liveState.adminBroadcast = broadcast;
    await persistLiveState();
    return res.json({ ok: true, adminBroadcast: broadcast });
  } catch (err) {
    console.error('Admin chat error:', err);
    return res.status(500).json({ error: 'Failed to broadcast admin message' });
  }
});

/**
 * Trigger a limited or regular Admin Abuse event across all connected players with timer.
 */
app.post('/api/admin/abuse', requireAdmin, async (req, res) => {
  try {
    const body = req.body;
    if (!isPlainObject(body)) return res.status(400).json({ error: 'Invalid request body' });

    const rawIdx = Number(body.eventIndex);
    if (!Number.isFinite(rawIdx) || rawIdx < 0 || rawIdx > MAX_EVENT_INDEX) {
      return res.status(400).json({ error: 'Invalid eventIndex' });
    }
    const eventIndex = Math.floor(rawIdx);
    const rawDur = Number(body.durationSec ?? 90);
    const durationSec = Number.isFinite(rawDur) ? Math.max(5, Math.min(3600, Math.floor(rawDur))) : 90;
    const durationMs = durationSec * 1000;
    const nowMs = Date.now();

    pruneLiveState(nowMs);
    const label = EVENT_LABELS[eventIndex] || ('EVENT #' + eventIndex);
    const existingIdx = liveState.adminAbuseEvents.findIndex((ev) => ev.eventIndex === eventIndex);
    const item = {
      id: 'abuse_' + nowMs + '_' + eventIndex + '_' + crypto.randomBytes(2).toString('hex'),
      eventIndex,
      label,
      durationMs,
      startedAtMs: nowMs,
      endsAtMs: nowMs + durationMs,
    };
    if (existingIdx >= 0) {
      liveState.adminAbuseEvents[existingIdx] = item;
    } else {
      liveState.adminAbuseEvents.push(item);
    }
    if (liveState.adminAbuseEvents.length > 10) {
      liveState.adminAbuseEvents = liveState.adminAbuseEvents.slice(-10);
    }
    await persistLiveState();
    return res.json({
      ok: true,
      eventIndex,
      label,
      durationSec,
      event: item,
      adminAbuseEvents: liveState.adminAbuseEvents,
    });
  } catch (err) {
    console.error('Admin abuse error:', err);
    return res.status(500).json({ error: 'Failed to trigger admin abuse event' });
  }
});

/**
 * End all active Admin Abuse & global events immediately across all players.
 */
app.post('/api/admin/abuse/end', requireAdmin, async (req, res) => {
  try {
    liveState.adminAbuseEvents = [];
    liveState.endAllSeq = Number(liveState.endAllSeq || 0) + 1;
    await persistLiveState();
    return res.json({
      ok: true,
      endAllSeq: liveState.endAllSeq,
      adminAbuseEvents: [],
    });
  } catch (err) {
    console.error('End all abuse events error:', err);
    return res.status(500).json({ error: 'Failed to end events' });
  }
});

app.listen(PORT, () => {
  console.log(`Garden Sim web & API server listening on port ${PORT}`);
});

connectMongo().catch((err) => {
  console.warn('MongoDB not connected yet:', err.message);
});
