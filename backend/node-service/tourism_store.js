'use strict';

const fs = require('node:fs');
const path = require('node:path');
const { DatabaseSync } = require('node:sqlite');

const BALASORE_CENTER = { lat: 21.4934, lon: 86.9135 };
const SCHEMA_FILE_PATH = path.join(__dirname, 'schema', 'tourism_locations.sql');

const VALID_TOURISM_CATEGORIES = Object.freeze([
  'BEACH',
  'TEMPLE',
  'NATURE',
  'HERITAGE',
  'CULTURE',
  'ECO_TOURISM',
]);

const CATEGORY_DEFAULT_SUBCATEGORY = Object.freeze({
  BEACH: 'Beach & Coast',
  TEMPLE: 'Temple & Shrine',
  NATURE: 'Nature & Wildlife',
  HERITAGE: 'Historical & Heritage',
  CULTURE: 'Arts & Culture',
  ECO_TOURISM: 'Eco-Tourism Site',
});

function haversineDistanceKm(lat1, lon1, lat2, lon2) {
  const toRad = (deg) => (deg * Math.PI) / 180;
  const earthRadiusKm = 6371.0;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
  return Number((earthRadiusKm * c).toFixed(2));
}

function escapeLikePattern(raw) {
  return String(raw || '')
    .replace(/\\/g, '\\\\')
    .replace(/%/g, '\\%')
    .replace(/_/g, '\\_');
}

function slugifyLocationName(name) {
  const base = String(name || '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, 48);
  return base || `balasore_spot_${Date.now().toString(36)}`;
}

function sanitizeOptionalHttpUrl(rawUrl) {
  if (rawUrl == null || String(rawUrl).trim() === '') return { ok: true, value: '' };
  const trimmed = String(rawUrl).trim();
  if (trimmed.length > 500) {
    return { ok: false, error: 'imageUrl must be 500 characters or fewer' };
  }
  try {
    const parsed = new URL(trimmed);
    if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
      return { ok: false, error: 'imageUrl must use http:// or https://' };
    }
    return { ok: true, value: parsed.href };
  } catch (_) {
    return { ok: false, error: 'imageUrl must be a valid http(s) URL' };
  }
}

function normalizeTagsInput(tagsInput) {
  if (tagsInput == null) return '';
  const list = Array.isArray(tagsInput)
    ? tagsInput
    : String(tagsInput).split(',');
  return list
    .map((t) => String(t || '').trim().toLowerCase())
    .filter(Boolean)
    .slice(0, 15)
    .join(',')
    .slice(0, 300);
}

function validateLocationInput(payload, { isUpdate = false } = {}) {
  const errors = [];
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) {
    return { ok: false, errors: ['Request body must be a JSON object'] };
  }

  const out = {};

  if (!isUpdate || Object.prototype.hasOwnProperty.call(payload, 'id')) {
    if (payload.id != null && String(payload.id).trim() !== '') {
      const id = String(payload.id).trim().toLowerCase();
      if (!/^[a-z0-9][a-z0-9_-]{1,62}$/.test(id)) {
        errors.push('id must be 2-63 lowercase letters, digits, underscores, or hyphens');
      } else {
        out.id = id;
      }
    }
  }

  if (!isUpdate || Object.prototype.hasOwnProperty.call(payload, 'name')) {
    const name = typeof payload.name === 'string' ? payload.name.trim() : '';
    if (name.length < 2 || name.length > 160) {
      errors.push('name is required and must be between 2 and 160 characters');
    } else {
      out.name = name;
    }
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'odiaName')) {
    const odiaName = String(payload.odiaName ?? '').trim();
    if (odiaName.length > 200) {
      errors.push('odiaName must be 200 characters or fewer');
    } else {
      out.odiaName = odiaName;
    }
  } else if (!isUpdate) {
    out.odiaName = '';
  }

  if (!isUpdate || Object.prototype.hasOwnProperty.call(payload, 'category')) {
    const category = String(payload.category ?? '').trim().toUpperCase();
    if (!VALID_TOURISM_CATEGORIES.includes(category)) {
      errors.push(`category must be one of: ${VALID_TOURISM_CATEGORIES.join(', ')}`);
    } else {
      out.category = category;
    }
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'subcategory')) {
    const sub = String(payload.subcategory ?? '').trim();
    if (sub.length > 80) {
      errors.push('subcategory must be 80 characters or fewer');
    } else {
      out.subcategory = sub;
    }
  } else if (!isUpdate) {
    out.subcategory = CATEGORY_DEFAULT_SUBCATEGORY[out.category] || 'Attraction';
  }

  const shortDescRaw =
    payload.shortDescription !== undefined ? payload.shortDescription : payload.description;
  if (!isUpdate || shortDescRaw !== undefined) {
    const shortDescription = typeof shortDescRaw === 'string' ? shortDescRaw.trim() : '';
    if (shortDescription.length < 8 || shortDescription.length > 500) {
      errors.push('shortDescription is required and must be between 8 and 500 characters');
    } else {
      out.shortDescription = shortDescription;
    }
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'detailedDescription')) {
    const detailed = String(payload.detailedDescription ?? '').trim();
    if (detailed.length > 2000) {
      errors.push('detailedDescription must be 2000 characters or fewer');
    } else {
      out.detailedDescription = detailed;
    }
  } else if (!isUpdate) {
    out.detailedDescription = out.shortDescription || '';
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'historicalSignificance')) {
    const hist = String(payload.historicalSignificance ?? '').trim();
    if (hist.length > 1000) {
      errors.push('historicalSignificance must be 1000 characters or fewer');
    } else {
      out.historicalSignificance = hist;
    }
  } else if (!isUpdate) {
    out.historicalSignificance = '';
  }

  const latRaw = payload.latitude !== undefined ? payload.latitude : payload.lat;
  if (!isUpdate || latRaw !== undefined) {
    const latitude = Number(latRaw);
    if (!Number.isFinite(latitude) || latitude < -90 || latitude > 90) {
      errors.push('latitude must be a valid number between -90 and 90');
    } else {
      out.latitude = Number(latitude.toFixed(6));
    }
  }

  const lonRaw = payload.longitude !== undefined ? payload.longitude : payload.lon;
  if (!isUpdate || lonRaw !== undefined) {
    const longitude = Number(lonRaw);
    if (!Number.isFinite(longitude) || longitude < -180 || longitude > 180) {
      errors.push('longitude must be a valid number between -180 and 180');
    } else {
      out.longitude = Number(longitude.toFixed(6));
    }
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'distanceFromTownKm') && payload.distanceFromTownKm !== '' && payload.distanceFromTownKm != null) {
    const dist = Number(payload.distanceFromTownKm);
    if (!Number.isFinite(dist) || dist < 0 || dist > 500) {
      errors.push('distanceFromTownKm must be between 0 and 500');
    } else {
      out.distanceFromTownKm = Number(dist.toFixed(2));
    }
  } else if (!isUpdate && out.latitude !== undefined && out.longitude !== undefined) {
    out.distanceFromTownKm = haversineDistanceKm(
      BALASORE_CENTER.lat,
      BALASORE_CENTER.lon,
      out.latitude,
      out.longitude
    );
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'address')) {
    const addr = String(payload.address ?? '').trim();
    if (addr.length > 240) {
      errors.push('address must be 240 characters or fewer');
    } else {
      out.address = addr || 'Balasore, Odisha';
    }
  } else if (!isUpdate) {
    out.address = 'Balasore, Odisha';
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'timings')) {
    const timings = String(payload.timings ?? '').trim();
    if (timings.length > 80) {
      errors.push('timings must be 80 characters or fewer');
    } else {
      out.timings = timings || '06:00 AM - 08:00 PM';
    }
  } else if (!isUpdate) {
    out.timings = '06:00 AM - 08:00 PM';
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'entryFee')) {
    const fee = String(payload.entryFee ?? '').trim();
    if (fee.length > 64) {
      errors.push('entryFee must be 64 characters or fewer');
    } else {
      out.entryFee = fee || 'Free';
    }
  } else if (!isUpdate) {
    out.entryFee = 'Free';
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'bestSeason')) {
    const season = String(payload.bestSeason ?? '').trim();
    if (season.length > 80) {
      errors.push('bestSeason must be 80 characters or fewer');
    } else {
      out.bestSeason = season || 'October - March';
    }
  } else if (!isUpdate) {
    out.bestSeason = 'October - March';
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'nearestTransitStop')) {
    const transit = String(payload.nearestTransitStop ?? '').trim();
    if (transit.length > 140) {
      errors.push('nearestTransitStop must be 140 characters or fewer');
    } else {
      out.nearestTransitStop = transit;
    }
  } else if (!isUpdate) {
    out.nearestTransitStop = '';
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'tags')) {
    out.tags = normalizeTagsInput(payload.tags);
  } else if (!isUpdate) {
    out.tags = '';
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'rating') && payload.rating !== '' && payload.rating != null) {
    const rating = Number(payload.rating);
    if (!Number.isFinite(rating) || rating < 1.0 || rating > 5.0) {
      errors.push('rating must be a number between 1.0 and 5.0');
    } else {
      out.rating = Number(rating.toFixed(1));
    }
  } else if (!isUpdate) {
    out.rating = 4.5;
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'reviewCount') && payload.reviewCount !== '' && payload.reviewCount != null) {
    const rc = Number(payload.reviewCount);
    if (!Number.isInteger(rc) || rc < 0 || rc > 1000000) {
      errors.push('reviewCount must be a non-negative integer');
    } else {
      out.reviewCount = rc;
    }
  } else if (!isUpdate) {
    out.reviewCount = 0;
  }

  if (Object.prototype.hasOwnProperty.call(payload, 'imageUrl')) {
    const urlCheck = sanitizeOptionalHttpUrl(payload.imageUrl);
    if (!urlCheck.ok) {
      errors.push(urlCheck.error);
    } else {
      out.imageUrl = urlCheck.value;
    }
  } else if (!isUpdate) {
    out.imageUrl = '';
  }

  if (errors.length > 0) {
    return { ok: false, errors };
  }
  return { ok: true, data: out };
}

function mapRowToLocation(row) {
  if (!row) return null;
  const tagsList = String(row.tags || '')
    .split(',')
    .map((t) => t.trim())
    .filter(Boolean);
  return {
    id: row.id,
    name: row.name,
    odiaName: row.odia_name || '',
    category: row.category,
    subcategory: row.subcategory || '',
    shortDescription: row.short_description,
    detailedDescription: row.detailed_description || row.short_description,
    historicalSignificance: row.historical_significance || '',
    latitude: Number(row.latitude),
    longitude: Number(row.longitude),
    coordinates: {
      lat: Number(row.latitude),
      lon: Number(row.longitude),
    },
    distanceFromTownKm: Number(row.distance_from_town_km || 0),
    address: row.address || 'Balasore, Odisha',
    timings: row.timings || '06:00 AM - 08:00 PM',
    entryFee: row.entry_fee || 'Free',
    bestSeason: row.best_season || 'October - March',
    nearestTransitStop: row.nearest_transit_stop || '',
    tags: tagsList,
    rating: Number(row.rating || 4.5),
    reviewCount: Number(row.review_count || 0),
    imageUrl: row.image_url || '',
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

function parseBboxParam(bboxRaw) {
  if (!bboxRaw) return null;
  const parts = String(bboxRaw)
    .split(',')
    .map((p) => Number(p.trim()));
  if (parts.length !== 4 || parts.some((n) => !Number.isFinite(n))) {
    return { invalid: true };
  }
  const [minLon, minLat, maxLon, maxLat] = parts;
  if (minLat < -90 || maxLat > 90 || minLon < -180 || maxLon > 180 || minLat > maxLat || minLon > maxLon) {
    return { invalid: true };
  }
  return { minLon, minLat, maxLon, maxLat };
}

function computeBounds(locations) {
  if (!locations.length) return null;
  let minLat = Infinity;
  let maxLat = -Infinity;
  let minLon = Infinity;
  let maxLon = -Infinity;
  locations.forEach((loc) => {
    if (loc.latitude < minLat) minLat = loc.latitude;
    if (loc.latitude > maxLat) maxLat = loc.latitude;
    if (loc.longitude < minLon) minLon = loc.longitude;
    if (loc.longitude > maxLon) maxLon = loc.longitude;
  });
  return {
    minLat: Number(minLat.toFixed(6)),
    maxLat: Number(maxLat.toFixed(6)),
    minLon: Number(minLon.toFixed(6)),
    maxLon: Number(maxLon.toFixed(6)),
  };
}

function createTourismStore({ dbPath = ':memory:', schemaPath = SCHEMA_FILE_PATH } = {}) {
  if (dbPath !== ':memory:') {
    fs.mkdirSync(path.dirname(dbPath), { recursive: true });
  }
  const db = new DatabaseSync(dbPath);
  db.exec('PRAGMA foreign_keys = ON;');
  const schemaSql = fs.readFileSync(schemaPath, 'utf8');
  db.exec(schemaSql);

  // Ensure older existing DB files get the `tags` column gracefully if upgraded in place
  const cols = db.prepare('PRAGMA table_info(balasore_tourist_locations)').all();
  if (!cols.some((c) => c.name === 'tags')) {
    db.exec("ALTER TABLE balasore_tourist_locations ADD COLUMN tags TEXT NOT NULL DEFAULT ''");
  }

  const getByIdStmt = db.prepare('SELECT * FROM balasore_tourist_locations WHERE id = ?');
  const getImagesByLocationStmt = db.prepare(
    'SELECT id, location_id, image_url, caption, sort_order, is_primary FROM balasore_tourist_images WHERE location_id = ? ORDER BY sort_order ASC, id ASC'
  );
  const listAllImagesStmt = db.prepare(
    'SELECT id, location_id, image_url, caption, sort_order, is_primary FROM balasore_tourist_images ORDER BY location_id ASC, sort_order ASC, id ASC'
  );
  const countAllStmt = db.prepare('SELECT COUNT(*) AS cnt FROM balasore_tourist_locations');
  const categoryCountsStmt = db.prepare(
    'SELECT category, COUNT(*) AS cnt FROM balasore_tourist_locations GROUP BY category'
  );
  const insertStmt = db.prepare(`
    INSERT INTO balasore_tourist_locations (
      id, name, odia_name, category, subcategory, short_description, detailed_description,
      historical_significance, latitude, longitude, distance_from_town_km, address,
      timings, entry_fee, best_season, nearest_transit_stop, tags, rating, review_count,
      image_url, created_at, updated_at
    ) VALUES (
      ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
    )
  `);
  const updateStmt = db.prepare(`
    UPDATE balasore_tourist_locations
    SET
      name = ?,
      odia_name = ?,
      category = ?,
      subcategory = ?,
      short_description = ?,
      detailed_description = ?,
      historical_significance = ?,
      latitude = ?,
      longitude = ?,
      distance_from_town_km = ?,
      address = ?,
      timings = ?,
      entry_fee = ?,
      best_season = ?,
      nearest_transit_stop = ?,
      tags = ?,
      rating = ?,
      review_count = ?,
      image_url = ?,
      updated_at = CURRENT_TIMESTAMP
    WHERE id = ?
  `);
  const deleteStmt = db.prepare('DELETE FROM balasore_tourist_locations WHERE id = ?');

  function getCategoryCounts() {
    const counts = { ALL: Number(countAllStmt.get().cnt || 0) };
    VALID_TOURISM_CATEGORIES.forEach((cat) => {
      counts[cat] = 0;
    });
    categoryCountsStmt.all().forEach((row) => {
      counts[row.category] = Number(row.cnt || 0);
    });
    return counts;
  }

  function listLocations({
    category = 'ALL',
    q = '',
    bbox = null,
    lat = null,
    lon = null,
    radiusKm = null,
    maxDistanceKm = null,
    limit = 100,
  } = {}) {
    const clauses = [];
    const params = [];

    const normalizedCat = String(category || 'ALL').trim().toUpperCase();
    if (normalizedCat && normalizedCat !== 'ALL') {
      clauses.push('category = ?');
      params.push(normalizedCat);
    }

    const searchQuery = String(q || '').trim();
    if (searchQuery) {
      const pattern = `%${escapeLikePattern(searchQuery.toLowerCase())}%`;
      clauses.push(
        `(LOWER(name) LIKE ? ESCAPE '\\' OR LOWER(odia_name) LIKE ? ESCAPE '\\' OR LOWER(subcategory) LIKE ? ESCAPE '\\' OR LOWER(short_description) LIKE ? ESCAPE '\\' OR LOWER(detailed_description) LIKE ? ESCAPE '\\' OR LOWER(address) LIKE ? ESCAPE '\\' OR LOWER(tags) LIKE ? ESCAPE '\\')`
      );
      params.push(pattern, pattern, pattern, pattern, pattern, pattern, pattern);
    }

    const parsedBbox = typeof bbox === 'string' ? parseBboxParam(bbox) : bbox;
    if (parsedBbox && parsedBbox.invalid) {
      const err = new Error('Invalid bbox parameter. Expected minLon,minLat,maxLon,maxLat');
      err.statusCode = 400;
      throw err;
    }
    if (parsedBbox) {
      clauses.push('latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?');
      params.push(parsedBbox.minLat, parsedBbox.maxLat, parsedBbox.minLon, parsedBbox.maxLon);
    }

    const whereSql = clauses.length ? `WHERE ${clauses.join(' AND ')}` : '';
    const safeLimit = Math.max(1, Math.min(200, Math.round(Number(limit) || 100)));

    const rows = db
      .prepare(`SELECT * FROM balasore_tourist_locations ${whereSql} ORDER BY rating DESC, name ASC LIMIT ?`)
      .all(...params, safeLimit);

    const imagesByLocation = new Map();
    listAllImagesStmt.all().forEach((imgRow) => {
      if (!imagesByLocation.has(imgRow.location_id)) {
        imagesByLocation.set(imgRow.location_id, []);
      }
      imagesByLocation.get(imgRow.location_id).push({
        id: imgRow.id,
        imageUrl: imgRow.image_url,
        caption: imgRow.caption || '',
        sortOrder: Number(imgRow.sort_order || 0),
        isPrimary: Boolean(imgRow.is_primary),
      });
    });

    let locations = rows.map((row) => {
      const mapped = mapRowToLocation(row);
      const gallery = imagesByLocation.get(mapped.id) || [];
      return {
        ...mapped,
        imageUrl: mapped.imageUrl || (gallery[0] ? gallery[0].imageUrl : ''),
        images: gallery,
        distanceFromCenterKm: haversineDistanceKm(
          BALASORE_CENTER.lat,
          BALASORE_CENTER.lon,
          mapped.latitude,
          mapped.longitude
        ),
      };
    });

    let activeMaxDistanceKm = null;
    if (maxDistanceKm !== null && maxDistanceKm !== '' && maxDistanceKm !== undefined && String(maxDistanceKm).trim().toUpperCase() !== 'ALL') {
      const parsedMaxDist = Number(maxDistanceKm);
      if (!Number.isFinite(parsedMaxDist) || parsedMaxDist <= 0 || parsedMaxDist > 500) {
        const err = new Error('maxDistanceKm must be a number between 0 and 500');
        err.statusCode = 400;
        throw err;
      }
      activeMaxDistanceKm = parsedMaxDist;
      locations = locations
        .filter((loc) => loc.distanceFromCenterKm <= activeMaxDistanceKm)
        .sort((a, b) => a.distanceFromCenterKm - b.distanceFromCenterKm);
    }

    const hasProxLat = lat !== null && lat !== '' && lat !== undefined;
    const hasProxLon = lon !== null && lon !== '' && lon !== undefined;
    const hasRadiusOnly = !hasProxLat && !hasProxLon && radiusKm !== null && radiusKm !== '' && radiusKm !== undefined;
    if (hasProxLat || hasProxLon || hasRadiusOnly) {
      const refLat = hasRadiusOnly ? BALASORE_CENTER.lat : Number(lat);
      const refLon = hasRadiusOnly ? BALASORE_CENTER.lon : Number(lon);
      if (!Number.isFinite(refLat) || refLat < -90 || refLat > 90 || !Number.isFinite(refLon) || refLon < -180 || refLon > 180) {
        const err = new Error('Invalid lat/lon proximity parameters');
        err.statusCode = 400;
        throw err;
      }
      locations = locations.map((loc) => ({
        ...loc,
        distanceFromQueryKm: haversineDistanceKm(refLat, refLon, loc.latitude, loc.longitude),
      }));
      if (radiusKm !== null && radiusKm !== '' && radiusKm !== undefined) {
        const maxRadius = Number(radiusKm);
        if (!Number.isFinite(maxRadius) || maxRadius <= 0 || maxRadius > 500) {
          const err = new Error('radiusKm must be a number between 0 and 500');
          err.statusCode = 400;
          throw err;
        }
        locations = locations.filter((loc) => loc.distanceFromQueryKm <= maxRadius);
      }
      locations.sort((a, b) => a.distanceFromQueryKm - b.distanceFromQueryKm);
    }

    const categoryCounts = getCategoryCounts();
    return {
      category: normalizedCat || 'ALL',
      query: searchQuery,
      maxDistanceKm: activeMaxDistanceKm,
      centerCoordinates: BALASORE_CENTER,
      count: locations.length,
      totalCount: categoryCounts.ALL,
      categories: VALID_TOURISM_CATEGORIES,
      categoryCounts,
      bounds: computeBounds(locations),
      locations,
    };
  }

  function getLocationById(id) {
    const cleanId = String(id || '').trim().toLowerCase();
    if (!cleanId || cleanId.length > 64) return null;
    const row = getByIdStmt.get(cleanId);
    const mapped = mapRowToLocation(row);
    if (!mapped) return null;
    const gallery = getImagesByLocationStmt.all(mapped.id).map((imgRow) => ({
      id: imgRow.id,
      imageUrl: imgRow.image_url,
      caption: imgRow.caption || '',
      sortOrder: Number(imgRow.sort_order || 0),
      isPrimary: Boolean(imgRow.is_primary),
    }));
    return {
      ...mapped,
      imageUrl: mapped.imageUrl || (gallery[0] ? gallery[0].imageUrl : ''),
      images: gallery,
    };
  }

  function createLocation(payload) {
    const validated = validateLocationInput(payload, { isUpdate: false });
    if (!validated.ok) {
      const err = new Error('Validation failed');
      err.statusCode = 400;
      err.details = validated.errors;
      throw err;
    }

    const data = validated.data;
    let id = data.id || slugifyLocationName(data.name);
    if (data.id && getByIdStmt.get(id)) {
      const err = new Error(`Location with id '${id}' already exists`);
      err.statusCode = 409;
      throw err;
    }
    if (!data.id && getByIdStmt.get(id)) {
      let suffix = 2;
      while (getByIdStmt.get(`${id}_${suffix}`)) {
        suffix += 1;
      }
      id = `${id}_${suffix}`;
    }

    insertStmt.run(
      id,
      data.name,
      data.odiaName,
      data.category,
      data.subcategory,
      data.shortDescription,
      data.detailedDescription,
      data.historicalSignificance,
      data.latitude,
      data.longitude,
      data.distanceFromTownKm,
      data.address,
      data.timings,
      data.entryFee,
      data.bestSeason,
      data.nearestTransitStop,
      data.tags,
      data.rating,
      data.reviewCount,
      data.imageUrl
    );

    return getLocationById(id);
  }

  function updateLocation(id, payload) {
    const existingRow = getByIdStmt.get(String(id || '').trim().toLowerCase());
    if (!existingRow) return null;

    const validated = validateLocationInput(payload, { isUpdate: true });
    if (!validated.ok) {
      const err = new Error('Validation failed');
      err.statusCode = 400;
      err.details = validated.errors;
      throw err;
    }

    const patch = validated.data;
    const nextLat = patch.latitude !== undefined ? patch.latitude : Number(existingRow.latitude);
    const nextLon = patch.longitude !== undefined ? patch.longitude : Number(existingRow.longitude);
    const nextDist =
      patch.distanceFromTownKm !== undefined
        ? patch.distanceFromTownKm
        : patch.latitude !== undefined || patch.longitude !== undefined
        ? haversineDistanceKm(BALASORE_CENTER.lat, BALASORE_CENTER.lon, nextLat, nextLon)
        : Number(existingRow.distance_from_town_km);

    updateStmt.run(
      patch.name !== undefined ? patch.name : existingRow.name,
      patch.odiaName !== undefined ? patch.odiaName : existingRow.odia_name,
      patch.category !== undefined ? patch.category : existingRow.category,
      patch.subcategory !== undefined ? patch.subcategory : existingRow.subcategory,
      patch.shortDescription !== undefined ? patch.shortDescription : existingRow.short_description,
      patch.detailedDescription !== undefined ? patch.detailedDescription : existingRow.detailed_description,
      patch.historicalSignificance !== undefined ? patch.historicalSignificance : existingRow.historical_significance,
      nextLat,
      nextLon,
      nextDist,
      patch.address !== undefined ? patch.address : existingRow.address,
      patch.timings !== undefined ? patch.timings : existingRow.timings,
      patch.entryFee !== undefined ? patch.entryFee : existingRow.entry_fee,
      patch.bestSeason !== undefined ? patch.bestSeason : existingRow.best_season,
      patch.nearestTransitStop !== undefined ? patch.nearestTransitStop : existingRow.nearest_transit_stop,
      patch.tags !== undefined ? patch.tags : existingRow.tags,
      patch.rating !== undefined ? patch.rating : Number(existingRow.rating),
      patch.reviewCount !== undefined ? patch.reviewCount : Number(existingRow.review_count),
      patch.imageUrl !== undefined ? patch.imageUrl : existingRow.image_url,
      existingRow.id
    );

    return getLocationById(existingRow.id);
  }

  function deleteLocation(id) {
    const cleanId = String(id || '').trim().toLowerCase();
    if (!cleanId) return false;
    const info = deleteStmt.run(cleanId);
    return Number(info.changes || 0) > 0;
  }

  function rateLocation(id, ratingValue) {
    const cleanId = String(id || '').trim().toLowerCase();
    if (!cleanId) return null;
    const numericRating = Number(ratingValue);
    if (!Number.isFinite(numericRating) || numericRating < 1 || numericRating > 5) {
      const err = new Error('rating must be a number between 1 and 5');
      err.statusCode = 400;
      throw err;
    }
    const existingRow = getByIdStmt.get(cleanId);
    if (!existingRow) return null;

    const currentCount = Math.max(0, Number(existingRow.review_count || 0));
    const currentRating = Number(existingRow.rating || 4.5);
    const effectiveWeight = currentCount > 0 ? currentCount : 1;
    const nextCount = currentCount + 1;
    const weightedAvg = (currentRating * effectiveWeight + numericRating) / (effectiveWeight + 1);
    const clampedAvg = Math.max(1.0, Math.min(5.0, Number(weightedAvg.toFixed(1))));

    db.prepare(
      'UPDATE balasore_tourist_locations SET rating = ?, review_count = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?'
    ).run(clampedAvg, nextCount, existingRow.id);

    return getLocationById(existingRow.id);
  }

  function close() {
    db.close();
  }

  return {
    listLocations,
    getLocationById,
    createLocation,
    updateLocation,
    rateLocation,
    deleteLocation,
    getCategoryCounts,
    close,
  };
}

module.exports = {
  BALASORE_CENTER,
  SCHEMA_FILE_PATH,
  VALID_TOURISM_CATEGORIES,
  haversineDistanceKm,
  validateLocationInput,
  parseBboxParam,
  createTourismStore,
};
