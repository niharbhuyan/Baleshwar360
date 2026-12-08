'use strict';

/**
 * MongoDB Schema & Validator for the 'Tourism' Collection (Balasore, Odisha)
 *
 * Required fields per specification:
 *  - locationName : String  (Official site name)
 *  - coordinates  : GeoJSON Point { type: 'Point', coordinates: [longitude, latitude] }
 *                   (indexed with 2dsphere; also exposes { lat, lng } for Google Maps)
 *  - description  : String  (Rich site description)
 *  - imageUrls    : [String] (Validated HTTPS image URLs for gallery/InfoWindow rendering)
 */

const BALASORE_MAP_CENTER = Object.freeze({
  lat: 21.4942,
  lng: 86.9336,
});

const ALLOWED_TOURISM_CATEGORIES = Object.freeze([
  'BEACH',
  'TEMPLE',
  'NATURE',
  'HERITAGE',
  'ECO_TOURISM',
  'CULTURE',
]);

/**
 * Validates that a URL uses an explicit http: or https: scheme (blocks javascript: and data: URIs).
 */
function isSafeHttpUrl(rawUrl) {
  if (typeof rawUrl !== 'string') return false;
  const trimmed = rawUrl.trim();
  if (!trimmed) return false;
  try {
    const parsed = new URL(trimmed);
    return parsed.protocol === 'https:' || parsed.protocol === 'http:';
  } catch (_) {
    return false;
  }
}

/**
 * MongoDB Native Collection Schema (`Tourism`) + Mongoose Schema Definition + Indexes
 */
const TOURISM_COLLECTION_SCHEMA = Object.freeze({
  collectionName: 'Tourism',
  indexes: [
    { key: { coordinates: '2dsphere' }, name: 'idx_tourism_coordinates_2dsphere' },
    { key: { locationName: 1 }, unique: true, name: 'idx_tourism_location_name_unique' },
    { key: { category: 1 }, name: 'idx_tourism_category' },
    { key: { locationName: 'text', description: 'text' }, name: 'idx_tourism_text_search' },
  ],
  mongooseSchemaDefinition: {
    locationName: {
      type: String,
      required: [true, 'locationName is required'],
      trim: true,
      unique: true,
      maxlength: 160,
    },
    coordinates: {
      type: {
        type: String,
        enum: ['Point'],
        required: true,
        default: 'Point',
      },
      // MongoDB GeoJSON coordinate order is strictly [longitude, latitude]
      coordinates: {
        type: [Number],
        required: true,
        validate: {
          validator: (arr) =>
            Array.isArray(arr) &&
            arr.length === 2 &&
            Number.isFinite(arr[0]) &&
            Number.isFinite(arr[1]) &&
            arr[0] >= -180 &&
            arr[0] <= 180 &&
            arr[1] >= -90 &&
            arr[1] <= 90,
          message: 'coordinates must be [longitude, latitude] within valid GPS ranges',
        },
      },
    },
    description: {
      type: String,
      required: [true, 'description is required'],
      trim: true,
      minlength: 10,
      maxlength: 2000,
    },
    imageUrls: {
      type: [String],
      required: [true, 'At least one image URL is required'],
      validate: {
        validator: (urls) =>
          Array.isArray(urls) && urls.length >= 1 && urls.every((u) => isSafeHttpUrl(u)),
        message: 'imageUrls must be a non-empty array of valid http/https URLs',
      },
    },
    category: {
      type: String,
      enum: ALLOWED_TOURISM_CATEGORIES,
      default: 'HERITAGE',
      index: true,
    },
    address: {
      type: String,
      default: 'Balasore District, Odisha',
      trim: true,
    },
    timings: {
      type: String,
      default: '06:00 AM – 07:00 PM',
      trim: true,
    },
    updatedAt: {
      type: Date,
      default: Date.now,
    },
  },
  jsonSchemaValidator: {
    $jsonSchema: {
      bsonType: 'object',
      required: ['locationName', 'coordinates', 'description', 'imageUrls'],
      properties: {
        locationName: {
          bsonType: 'string',
          minLength: 2,
          maxLength: 160,
        },
        coordinates: {
          bsonType: 'object',
          required: ['type', 'coordinates'],
          properties: {
            type: { enum: ['Point'] },
            coordinates: {
              bsonType: 'array',
              minItems: 2,
              maxItems: 2,
              items: { bsonType: 'double' },
            },
          },
        },
        description: {
          bsonType: 'string',
          minLength: 10,
        },
        imageUrls: {
          bsonType: 'array',
          minItems: 1,
          items: {
            bsonType: 'string',
            pattern: '^https?://',
          },
        },
        category: {
          enum: ALLOWED_TOURISM_CATEGORIES,
        },
      },
    },
  },
});

/**
 * Curated Balasore 'Tourism' Collection Seed Documents
 * Strictly follows { locationName, coordinates (GeoJSON Point), description, imageUrls }
 */
const BALASORE_TOURISM_COLLECTION_SEED = Object.freeze([
  {
    id: 'chandipur-beach',
    locationName: 'Chandipur Beach (Vanishing Sea)',
    coordinates: { type: 'Point', coordinates: [87.0149, 21.4389] },
    description:
      'World-famous tidal beach in Balasore where the Bay of Bengal recedes up to 5 km during low tide, letting visitors walk on the rippled seabed alongside red crabs and prehistoric horseshoe crabs.',
    imageUrls: [
      'https://images.unsplash.com/photo-1507525428034-b723cf961d3e?auto=format&fit=crop&w=1600&q=85',
      'https://images.unsplash.com/photo-1519046904884-53103b34b206?auto=format&fit=crop&w=1600&q=85',
    ],
    category: 'BEACH',
    address: 'Chandipur, Balasore District, Odisha 756025',
    timings: 'Open 24 Hours (Best during Low Tide)',
  },
  {
    id: 'remuna-khirachora-gopinath',
    locationName: 'Khirachora Gopinath Temple, Remuna',
    coordinates: { type: 'Point', coordinates: [86.8726, 21.5313] },
    description:
      'Revered 13th-century Eastern Ganga Vaishnava temple in Remuna built by King Langula Narasingha Deva I, celebrated across India for its divine Amrita Keli condensed milk Khira prasad.',
    imageUrls: [
      'https://images.unsplash.com/photo-1582510003544-4d00b7f74220?auto=format&fit=crop&w=1600&q=85',
      'https://images.unsplash.com/photo-1609766857041-ed402ea8069a?auto=format&fit=crop&w=1600&q=85',
    ],
    category: 'TEMPLE',
    address: 'Remuna, Balasore District, Odisha 756019',
    timings: '05:00 AM – 09:00 PM',
  },
  {
    id: 'panchalingeswar-temple',
    locationName: 'Panchalingeswar Hill Shrine',
    coordinates: { type: 'Point', coordinates: [86.7317, 21.4184] },
    description:
      'Scenic hilltop Shiva shrine nestled in the Nilagiri hills where devotees ascend 260+ forest steps to touch five Swayambhu Shivalingas submerged under a cool perennial mountain spring.',
    imageUrls: [
      'https://images.unsplash.com/photo-1548013146-72479768bada?auto=format&fit=crop&w=1600&q=85',
      'https://images.unsplash.com/photo-1518709268805-4e9042af9f23?auto=format&fit=crop&w=1600&q=85',
    ],
    category: 'TEMPLE',
    address: 'Panchalingeswar, Nilagiri, Balasore, Odisha 756040',
    timings: '05:30 AM – 07:30 PM',
  },
  {
    id: 'emami-jagannath-temple',
    locationName: 'Emami Jagannath Temple, Balgopalpur',
    coordinates: { type: 'Point', coordinates: [86.8673, 21.5255] },
    description:
      'Architectural landmark in Balgopalpur crafted in pink sandstone by 300 traditional Kalinga sculptors, uniting Puri Srimandira traditions with Konark solar chariot carvings.',
    imageUrls: [
      'https://images.unsplash.com/photo-1561361513-2d000a50f0dc?auto=format&fit=crop&w=1600&q=85',
    ],
    category: 'TEMPLE',
    address: 'Balgopalpur, Remuna Block, Balasore, Odisha 756020',
    timings: '06:00 AM – 08:30 PM',
  },
  {
    id: 'kuldiha-wildlife-sanctuary',
    locationName: 'Kuldiha Wildlife Sanctuary',
    coordinates: { type: 'Point', coordinates: [86.6208, 21.4046] },
    description:
      '272.75 sq km Eastern Ghats sal forest sanctuary connected to Similipal via the Nato–Sukhuapata hill corridor, sheltering wild Asian elephants, gaur, giant squirrels, and hornbills.',
    imageUrls: [
      'https://images.unsplash.com/photo-1448375240586-882707db888b?auto=format&fit=crop&w=1600&q=85',
    ],
    category: 'NATURE',
    address: 'Kuldiha, Nilagiri, Balasore, Odisha 756040',
    timings: '07:00 AM – 04:00 PM',
  },
  {
    id: 'raibania-fort',
    locationName: 'Raibania Medieval Fort Complex',
    coordinates: { type: 'Point', coordinates: [87.1772, 21.9114] },
    description:
      'Eastern India’s largest medieval laterite stone fortress complex near Jaleswar, commissioned by the Eastern Ganga monarchs to guard Kalinga’s northern Subarnarekha frontier.',
    imageUrls: [
      'https://images.unsplash.com/photo-1599661046289-e31897846e41?auto=format&fit=crop&w=1600&q=85',
    ],
    category: 'HERITAGE',
    address: 'Raibania, Jaleswar, Balasore, Odisha 756033',
    timings: '07:00 AM – 05:30 PM',
  },
  {
    id: 'talsari-beach',
    locationName: 'Talsari Beach & Subarnarekha Estuary',
    coordinates: { type: 'Point', coordinates: [87.4694, 21.6061] },
    description:
      'Tranquil northernmost Odisha shoreline lined with rhythmic rows of palm trees, red sandbars, and serene backwater boat crossings near the Subarnarekha river mouth.',
    imageUrls: [
      'https://images.unsplash.com/photo-1506744038136-46273834b3fb?auto=format&fit=crop&w=1600&q=85',
    ],
    category: 'BEACH',
    address: 'Talsari, Bhograi, Balasore, Odisha 756085',
    timings: '05:30 AM – 06:30 PM',
  },
  {
    id: 'bichitrapur-mangrove-sanctuary',
    locationName: 'Bichitrapur Mangrove Eco-Park',
    coordinates: { type: 'Point', coordinates: [87.4258, 21.5778] },
    description:
      '563-hectare estuarine mangrove sanctuary at the Subarnarekha delta offering community-led eco-boating through tidal creeks rich in winter migratory birds and coastal biodiversity.',
    imageUrls: [
      'https://images.unsplash.com/photo-1470071459604-3b5ec3a7fe05?auto=format&fit=crop&w=1600&q=85',
    ],
    category: 'ECO_TOURISM',
    address: 'Bichitrapur, Bhograi, Balasore, Odisha 756085',
    timings: '07:00 AM – 05:00 PM',
  },
]);

/**
 * Validates and sanitizes an incoming Tourism document payload before MongoDB persistence.
 * Prevents NoSQL operator injection and rejects unsafe URL schemes.
 */
function validateAndNormalizeTourismDocument(input) {
  if (!input || typeof input !== 'object' || Array.isArray(input)) {
    throw new Error('Tourism document must be a plain object');
  }
  const locationName = typeof input.locationName === 'string' ? input.locationName.trim() : '';
  const description = typeof input.description === 'string' ? input.description.trim() : '';

  if (locationName.length < 2 || locationName.length > 160) {
    throw new Error('locationName must be a string between 2 and 160 characters');
  }
  if (description.length < 10 || description.length > 2000) {
    throw new Error('description must be a string between 10 and 2000 characters');
  }

  // Support either GeoJSON { type: 'Point', coordinates: [lng, lat] } or { lat, lng }
  let lng;
  let lat;
  if (
    input.coordinates &&
    input.coordinates.type === 'Point' &&
    Array.isArray(input.coordinates.coordinates) &&
    input.coordinates.coordinates.length === 2
  ) {
    lng = Number(input.coordinates.coordinates[0]);
    lat = Number(input.coordinates.coordinates[1]);
  } else if (input.coordinates && input.coordinates.lat !== undefined && input.coordinates.lng !== undefined) {
    lat = Number(input.coordinates.lat);
    lng = Number(input.coordinates.lng);
  } else {
    throw new Error('coordinates must be GeoJSON Point [lng, lat] or { lat, lng }');
  }

  if (!Number.isFinite(lat) || !Number.isFinite(lng) || lat < -90 || lat > 90 || lng < -180 || lng > 180) {
    throw new Error('coordinates must contain finite latitude (-90..90) and longitude (-180..180)');
  }

  const imageUrls = Array.isArray(input.imageUrls)
    ? input.imageUrls.map((u) => (typeof u === 'string' ? u.trim() : '')).filter((u) => isSafeHttpUrl(u))
    : [];
  if (imageUrls.length === 0) {
    throw new Error('imageUrls must include at least one valid http/https image URL');
  }

  const rawCategory = typeof input.category === 'string' ? input.category.trim().toUpperCase() : 'HERITAGE';
  const category = ALLOWED_TOURISM_CATEGORIES.includes(rawCategory) ? rawCategory : 'HERITAGE';

  return {
    id:
      typeof input.id === 'string' && input.id.trim()
        ? input.id.trim().toLowerCase().replace(/[^a-z0-9-]/g, '-')
        : locationName.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, ''),
    locationName,
    coordinates: {
      type: 'Point',
      coordinates: [lng, lat],
    },
    description,
    imageUrls,
    category,
    address: typeof input.address === 'string' ? input.address.trim() : 'Balasore District, Odisha',
    timings: typeof input.timings === 'string' ? input.timings.trim() : '06:00 AM – 07:00 PM',
    updatedAt: new Date().toISOString(),
  };
}

/**
 * Formats a MongoDB 'Tourism' document into a frontend-friendly payload containing both
 * GeoJSON coordinates and explicit { lat, lng } for Google Maps markers.
 */
function serializeTourismForGoogleMaps(doc) {
  const [lng, lat] = doc.coordinates.coordinates;
  return {
    id: doc.id || doc._id?.toString() || doc.locationName.toLowerCase().replace(/[^a-z0-9]+/g, '-'),
    locationName: doc.locationName,
    coordinates: {
      type: 'Point',
      coordinates: [lng, lat],
      lat,
      lng,
    },
    description: doc.description,
    imageUrls: (doc.imageUrls || []).filter((u) => isSafeHttpUrl(u)),
    category: doc.category || 'HERITAGE',
    address: doc.address || 'Balasore District, Odisha',
    timings: doc.timings || '06:00 AM – 07:00 PM',
  };
}

/**
 * Creates a Mongoose Model bound to the 'Tourism' collection when Mongoose is installed.
 */
function createTourismMongooseModel(mongooseInstance) {
  if (!mongooseInstance || !mongooseInstance.Schema) {
    throw new Error('A valid mongoose instance is required');
  }
  if (mongooseInstance.models && mongooseInstance.models.Tourism) {
    return mongooseInstance.models.Tourism;
  }
  const schema = new mongooseInstance.Schema(TOURISM_COLLECTION_SCHEMA.mongooseSchemaDefinition, {
    collection: TOURISM_COLLECTION_SCHEMA.collectionName,
    timestamps: true,
  });
  schema.index({ coordinates: '2dsphere' });
  schema.index({ locationName: 'text', description: 'text' });
  return mongooseInstance.model('Tourism', schema, TOURISM_COLLECTION_SCHEMA.collectionName);
}

module.exports = {
  BALASORE_MAP_CENTER,
  ALLOWED_TOURISM_CATEGORIES,
  TOURISM_COLLECTION_SCHEMA,
  BALASORE_TOURISM_COLLECTION_SEED,
  isSafeHttpUrl,
  validateAndNormalizeTourismDocument,
  serializeTourismForGoogleMaps,
  createTourismMongooseModel,
};
