'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');

const CIVIC_SCHEMA_PATH = path.join(__dirname, 'schema', 'civic_reports.sql');

const VALID_CIVIC_CATEGORIES = Object.freeze([
  'POTHOLES',
  'SANITATION',
  'LIGHTING',
  'DRAINAGE',
  'WATER_SUPPLY',
]);

const VALID_CIVIC_STATUSES = Object.freeze([
  'REPORTED',
  'IN_PROGRESS',
  'RESOLVED',
]);

const MAX_PHOTO_DATA_URL_LENGTH = 260000; // ~190 KB base64 image cap per photo
const MAX_CIVIC_PHOTOS = 4;

function buildCivicIllustrationDataUrl({ angle, title, subtitle, bgStart, bgEnd, accent }) {
  const escXml = (s) =>
    String(s || '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 360">
    <defs>
      <linearGradient id="g" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0%" stop-color="${escXml(bgStart)}"/>
        <stop offset="100%" stop-color="${escXml(bgEnd)}"/>
      </linearGradient>
    </defs>
    <rect width="640" height="360" fill="url(#g)"/>
    <circle cx="545" cy="95" r="88" fill="rgba(255,255,255,0.08)"/>
    <circle cx="510" cy="285" r="120" fill="rgba(255,255,255,0.06)"/>
    <rect x="34" y="34" width="184" height="30" rx="15" fill="rgba(0,0,0,0.34)" stroke="${escXml(accent)}" stroke-width="1.5"/>
    <text x="50" y="54" fill="${escXml(accent)}" font-family="system-ui,Segoe UI,sans-serif" font-size="13" font-weight="800" letter-spacing="0.8">${escXml(angle)}</text>
    <text x="34" y="182" fill="#ffffff" font-family="system-ui,Segoe UI,sans-serif" font-size="29" font-weight="800">${escXml(title)}</text>
    <text x="34" y="218" fill="rgba(255,255,255,0.88)" font-family="system-ui,Segoe UI,sans-serif" font-size="17" font-weight="500">${escXml(subtitle)}</text>
    <rect x="34" y="286" width="248" height="34" rx="10" fill="rgba(15,23,42,0.45)"/>
    <text x="50" y="308" fill="#e2e8f0" font-family="system-ui,Segoe UI,sans-serif" font-size="13" font-weight="700">Balasore Civic Eye • Geo-Tagged</text>
  </svg>`;
  return `data:image/svg+xml;base64,${Buffer.from(svg, 'utf8').toString('base64')}`;
}

const DEFAULT_SEEDED_CIVIC_GALLERIES = Object.freeze({
  civic_station_sq_pothole: [
    buildCivicIllustrationDataUrl({
      angle: 'WIDE ROAD VIEW',
      title: 'Station Square Pothole Cluster',
      subtitle: 'Waterlogged asphalt depression beside auto-rickshaw bay',
      bgStart: '#7c2d12',
      bgEnd: '#ea580c',
      accent: '#fed7aa',
    }),
    buildCivicIllustrationDataUrl({
      angle: 'DEPTH CLOSE-UP',
      title: '18 cm Asphalt Crater Edge',
      subtitle: 'Standing monsoon runoff obscuring road surface for 2-wheelers',
      bgStart: '#1e293b',
      bgEnd: '#c2410c',
      accent: '#fde68a',
    }),
    buildCivicIllustrationDataUrl({
      angle: 'TRAFFIC IMPACT',
      title: 'Evening Commuter Bottleneck',
      subtitle: 'Vehicles swerving toward Sahadevkhunta junction lane',
      bgStart: '#0f172a',
      bgEnd: '#b45309',
      accent: '#fef08a',
    }),
  ],
  civic_chandipur_road_lights: [
    buildCivicIllustrationDataUrl({
      angle: 'NIGHT CORRIDOR',
      title: '4 Unlit LED Poles • Proof Road',
      subtitle: 'Dark stretch after 7 PM along Chandipur Road junction',
      bgStart: '#0f172a',
      bgEnd: '#312e81',
      accent: '#fde047',
    }),
    buildCivicIllustrationDataUrl({
      angle: 'POLE JUNCTION BOX',
      title: 'Flickering Feeder Relay',
      subtitle: 'Overhead timer relay tripping intermittently during coastal wind',
      bgStart: '#1e1b4b',
      bgEnd: '#1d4ed8',
      accent: '#bae6fd',
    }),
  ],
  civic_ot_road_drainage: [
    buildCivicIllustrationDataUrl({
      angle: 'BEFORE DESILTING',
      title: 'FM College Culvert Grating',
      subtitle: 'Silt & stormwater pooling across OT Road shoulder',
      bgStart: '#164e63',
      bgEnd: '#0369a1',
      accent: '#a5f3fc',
    }),
    buildCivicIllustrationDataUrl({
      angle: 'RESOLVED • CLEAR',
      title: 'Storm Drain Cleared ✓',
      subtitle: 'Municipal sanitation squad restored full rainwater outflow',
      bgStart: '#064e3b',
      bgEnd: '#059669',
      accent: '#a7f3d0',
    }),
  ],
});

function sanitizePhotoUrl(raw) {
  if (raw == null || String(raw).trim() === '') return { ok: true, value: '' };
  const trimmed = String(raw).trim();
  if (/^data:image\/(png|jpeg|jpg|webp);base64,[A-Za-z0-9+/=]+$/i.test(trimmed)) {
    if (trimmed.length > MAX_PHOTO_DATA_URL_LENGTH) {
      return { ok: false, error: 'Attached photo is too large (max ~190 KB compressed)' };
    }
    return { ok: true, value: trimmed };
  }
  if (trimmed.length > 500) {
    return { ok: false, error: 'photoUrl must be 500 characters or fewer' };
  }
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
      return { ok: false, error: 'photoUrl must use http://, https://, or an image data URL' };
    }
    return { ok: true, value: parsed.href };
  } catch (_) {
    return { ok: false, error: 'photoUrl must be a valid image URL' };
  }
}

function parseStoredPhotoUrls(raw, reportId = '') {
  const str = String(raw || '').trim();
  let list = [];
  if (str.startsWith('[')) {
    try {
      const parsed = JSON.parse(str);
      if (Array.isArray(parsed)) {
        list = parsed.map((item) => String(item || '').trim()).filter(Boolean);
      }
    } catch (_) {
      list = [];
    }
  } else if (str.includes('|||')) {
    list = str.split('|||').map((item) => item.trim()).filter(Boolean);
  } else if (str) {
    list = [str];
  }
  if (!list.length && reportId && DEFAULT_SEEDED_CIVIC_GALLERIES[reportId]) {
    return [...DEFAULT_SEEDED_CIVIC_GALLERIES[reportId]];
  }
  return list.slice(0, MAX_CIVIC_PHOTOS);
}

function serializePhotoUrls(photoUrls) {
  const list = Array.isArray(photoUrls) ? photoUrls.filter(Boolean).slice(0, MAX_CIVIC_PHOTOS) : [];
  if (!list.length) return '';
  if (list.length === 1) return list[0];
  return JSON.stringify(list);
}

function validateCivicReportInput(payload) {
  const errors = [];
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) {
    return { ok: false, errors: ['Request body must be a JSON object'] };
  }

  const out = {};

  const title = typeof payload.title === 'string' ? payload.title.trim() : '';
  if (title.length < 4 || title.length > 160) {
    errors.push('title is required and must be between 4 and 160 characters');
  } else {
    out.title = title;
  }

  const category = String(payload.category || '').trim().toUpperCase();
  if (!VALID_CIVIC_CATEGORIES.includes(category)) {
    errors.push(`category must be one of: ${VALID_CIVIC_CATEGORIES.join(', ')}`);
  } else {
    out.category = category;
  }

  const description = typeof payload.description === 'string' ? payload.description.trim() : '';
  if (description.length < 8 || description.length > 800) {
    errors.push('description is required and must be between 8 and 800 characters');
  } else {
    out.description = description;
  }

  const ward = String(payload.ward ?? 'Balasore Municipality').trim();
  if (ward.length > 80) {
    errors.push('ward must be 80 characters or fewer');
  } else {
    out.ward = ward || 'Balasore Municipality';
  }

  const address = String(payload.address ?? 'Balasore, Odisha').trim();
  if (address.length > 240) {
    errors.push('address must be 240 characters or fewer');
  } else {
    out.address = address || 'Balasore, Odisha';
  }

  const lat = Number(payload.latitude !== undefined ? payload.latitude : 21.4934);
  const lon = Number(payload.longitude !== undefined ? payload.longitude : 86.9135);
  if (!Number.isFinite(lat) || lat < -90 || lat > 90) {
    errors.push('latitude must be between -90 and 90');
  } else {
    out.latitude = Number(lat.toFixed(6));
  }
  if (!Number.isFinite(lon) || lon < -180 || lon > 180) {
    errors.push('longitude must be between -180 and 180');
  } else {
    out.longitude = Number(lon.toFixed(6));
  }

  const reporterName = String(payload.reporterName ?? 'Balasore Citizen').trim();
  if (reporterName.length > 80) {
    errors.push('reporterName must be 80 characters or fewer');
  } else {
    out.reporterName = reporterName || 'Balasore Citizen';
  }

  const rawPhotos = [];
  if (Array.isArray(payload.photoUrls)) {
    if (payload.photoUrls.length > MAX_CIVIC_PHOTOS) {
      errors.push(`photoUrls supports a maximum of ${MAX_CIVIC_PHOTOS} photos per report`);
    }
    payload.photoUrls.slice(0, MAX_CIVIC_PHOTOS).forEach((item) => {
      if (item != null && String(item).trim() !== '') {
        rawPhotos.push(item);
      }
    });
  } else if (payload.photoUrls !== undefined && payload.photoUrls !== null) {
    errors.push('photoUrls must be an array of image URLs or data URLs');
  }
  if (payload.photoUrl != null && String(payload.photoUrl).trim() !== '' && rawPhotos.length === 0) {
    rawPhotos.push(payload.photoUrl);
  }

  const cleanPhotos = [];
  for (const item of rawPhotos) {
    const check = sanitizePhotoUrl(item);
    if (!check.ok) {
      errors.push(check.error);
      break;
    }
    if (check.value && !cleanPhotos.includes(check.value)) {
      cleanPhotos.push(check.value);
    }
  }
  out.photoUrls = cleanPhotos;
  out.photoUrl = cleanPhotos[0] || '';
  out.storedPhotoColumn = serializePhotoUrls(cleanPhotos);

  if (errors.length > 0) {
    return { ok: false, errors };
  }
  return { ok: true, data: out };
}

function mapCivicRow(row) {
  if (!row) return null;
  const photoUrls = parseStoredPhotoUrls(row.photo_url, row.id);
  return {
    id: row.id,
    title: row.title,
    category: row.category,
    description: row.description,
    ward: row.ward,
    address: row.address,
    latitude: Number(row.latitude),
    longitude: Number(row.longitude),
    status: row.status,
    photoUrl: photoUrls[0] || '',
    photoUrls,
    upvotes: Number(row.upvotes || 0),
    reporterName: row.reporter_name || 'Balasore Citizen',
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

function createCivicStore({ dbPath = ':memory:', schemaPath = CIVIC_SCHEMA_PATH } = {}) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }
  const db = new DatabaseSync(dbPath);
  const schemaSql = fs.readFileSync(schemaPath, 'utf8');
  db.exec(schemaSql);

  const getByIdStmt = db.prepare('SELECT * FROM civic_eye_reports WHERE id = ?');
  const statusCountsStmt = db.prepare('SELECT status, COUNT(*) AS cnt FROM civic_eye_reports GROUP BY status');
  const categoryCountsStmt = db.prepare('SELECT category, COUNT(*) AS cnt FROM civic_eye_reports GROUP BY category');
  const totalCountStmt = db.prepare('SELECT COUNT(*) AS cnt FROM civic_eye_reports');

  const insertStmt = db.prepare(`
    INSERT INTO civic_eye_reports (
      id, title, category, description, ward, address, latitude, longitude,
      status, photo_url, upvotes, reporter_name, created_at, updated_at
    ) VALUES (
      ?, ?, ?, ?, ?, ?, ?, ?, 'REPORTED', ?, 1, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
    )
  `);

  const upvoteStmt = db.prepare(`
    UPDATE civic_eye_reports
    SET upvotes = upvotes + 1, updated_at = CURRENT_TIMESTAMP
    WHERE id = ?
  `);

  const updateStatusStmt = db.prepare(`
    UPDATE civic_eye_reports
    SET status = ?, updated_at = CURRENT_TIMESTAMP
    WHERE id = ?
  `);

  function getSummaryCounts() {
    const statusCounts = { ALL: Number(totalCountStmt.get().cnt || 0), REPORTED: 0, IN_PROGRESS: 0, RESOLVED: 0 };
    statusCountsStmt.all().forEach((r) => {
      statusCounts[r.status] = Number(r.cnt || 0);
    });
    const categoryCounts = { ALL: statusCounts.ALL };
    VALID_CIVIC_CATEGORIES.forEach((c) => {
      categoryCounts[c] = 0;
    });
    categoryCountsStmt.all().forEach((r) => {
      categoryCounts[r.category] = Number(r.cnt || 0);
    });
    return { statusCounts, categoryCounts };
  }

  function listReports({ category = 'ALL', status = 'ALL', limit = 60 } = {}) {
    const clauses = [];
    const params = [];

    const cat = String(category || 'ALL').trim().toUpperCase();
    if (cat && cat !== 'ALL') {
      clauses.push('category = ?');
      params.push(cat);
    }

    const stat = String(status || 'ALL').trim().toUpperCase();
    if (stat && stat !== 'ALL') {
      clauses.push('status = ?');
      params.push(stat);
    }

    const whereSql = clauses.length ? `WHERE ${clauses.join(' AND ')}` : '';
    const safeLimit = Math.max(1, Math.min(100, Math.round(Number(limit) || 60)));

    const rows = db
      .prepare(`SELECT * FROM civic_eye_reports ${whereSql} ORDER BY upvotes DESC, created_at DESC LIMIT ?`)
      .all(...params, safeLimit);

    const { statusCounts, categoryCounts } = getSummaryCounts();
    return {
      category: cat || 'ALL',
      status: stat || 'ALL',
      count: rows.length,
      totalCount: statusCounts.ALL,
      categories: VALID_CIVIC_CATEGORIES,
      statuses: VALID_CIVIC_STATUSES,
      statusCounts,
      categoryCounts,
      reports: rows.map(mapCivicRow),
    };
  }

  function getReportById(id) {
    const clean = String(id || '').trim();
    if (!clean || clean.length > 64) return null;
    return mapCivicRow(getByIdStmt.get(clean));
  }

  function createReport(payload) {
    const check = validateCivicReportInput(payload);
    if (!check.ok) {
      const err = new Error('Validation failed');
      err.statusCode = 400;
      err.details = check.errors;
      throw err;
    }

    const data = check.data;
    const baseSlug = data.title
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '_')
      .replace(/^_+|_+$/g, '')
      .slice(0, 28);
    const id = `civic_${baseSlug || 'report'}_${Date.now().toString(36)}`;

    insertStmt.run(
      id,
      data.title,
      data.category,
      data.description,
      data.ward,
      data.address,
      data.latitude,
      data.longitude,
      data.storedPhotoColumn,
      data.reporterName
    );
    return getReportById(id);
  }

  function upvoteReport(id) {
    const clean = String(id || '').trim();
    if (!clean) return null;
    const info = upvoteStmt.run(clean);
    if (!info.changes) return null;
    return getReportById(clean);
  }

  function updateReportStatus(id, nextStatus) {
    const clean = String(id || '').trim();
    const normalized = String(nextStatus || '').trim().toUpperCase();
    if (!VALID_CIVIC_STATUSES.includes(normalized)) {
      const err = new Error(`status must be one of: ${VALID_CIVIC_STATUSES.join(', ')}`);
      err.statusCode = 400;
      throw err;
    }
    const info = updateStatusStmt.run(normalized, clean);
    if (!info.changes) return null;
    return getReportById(clean);
  }

  function close() {
    db.close();
  }

  return {
    listReports,
    getReportById,
    createReport,
    upvoteReport,
    updateReportStatus,
    close,
  };
}

module.exports = {
  CIVIC_SCHEMA_PATH,
  VALID_CIVIC_CATEGORIES,
  VALID_CIVIC_STATUSES,
  MAX_CIVIC_PHOTOS,
  parseStoredPhotoUrls,
  validateCivicReportInput,
  createCivicStore,
};
