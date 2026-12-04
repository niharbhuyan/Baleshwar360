import { PermissionsAndroid, Platform } from 'react-native';
import { GpsCoordinate, TouristHotspot } from '../types/balasore';

export const BALASORE_TOWN_COORDINATE: GpsCoordinate = {
  latitude: 21.4934,
  longitude: 86.9135,
};

interface GeolocationPositionLike {
  coords?: {
    latitude?: number;
    longitude?: number;
    accuracy?: number | null;
  };
  timestamp?: number;
}

interface GeolocationApiLike {
  getCurrentPosition?: (
    success: (pos: GeolocationPositionLike) => void,
    error?: (err: { message?: string }) => void,
    options?: {
      enableHighAccuracy?: boolean;
      timeout?: number;
      maximumAge?: number;
    }
  ) => void;
}

/**
 * Computes great-circle Haversine distance in kilometers between two GPS points.
 */
export function computeHaversineDistanceKm(
  lat1: number,
  lon1: number,
  lat2: number,
  lon2: number
): number {
  const toRad = (deg: number) => (deg * Math.PI) / 180;
  const earthRadiusKm = 6371.0;
  const dLat = toRad(lat2 - lat1);
  const dLon = toRad(lon2 - lon1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
  const c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(Math.max(0, 1 - a)));
  return Math.round(earthRadiusKm * c * 10) / 10;
}

/**
 * Requests location permission (Android runtime prompt) and acquires the user's live GPS coordinate.
 */
export async function requestAndGetCurrentGpsLocation(): Promise<{
  granted: boolean;
  coordinate: GpsCoordinate | null;
  statusMessage: string;
}> {
  if (Platform.OS === 'android') {
    try {
      const grantedResult = await PermissionsAndroid.request(
        PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION,
        {
          title: 'Baleshwar 360 GPS Location Permission',
          message:
            'Allow Baleshwar 360 to measure distance to Balasore tourist landmarks and start turn-by-turn GPS navigation.',
          buttonPositive: 'Allow GPS',
          buttonNegative: 'Not Now',
        }
      );
      if (grantedResult !== PermissionsAndroid.RESULTS.GRANTED) {
        return {
          granted: false,
          coordinate: null,
          statusMessage: 'Location permission declined — showing distances from Balasore Town.',
        };
      }
    } catch {
      return {
        granted: false,
        coordinate: null,
        statusMessage: 'Unable to request Android GPS permission.',
      };
    }
  }

  const geo: GeolocationApiLike | undefined =
    typeof globalThis !== 'undefined'
      ? ((globalThis as unknown as { navigator?: { geolocation?: GeolocationApiLike } }).navigator
          ?.geolocation as GeolocationApiLike | undefined)
      : undefined;

  if (!geo || typeof geo.getCurrentPosition !== 'function') {
    return {
      granted: true,
      coordinate: null,
      statusMessage: 'Device GPS service unavailable — using Balasore Town reference.',
    };
  }

  return new Promise((resolve) => {
    geo.getCurrentPosition?.(
      (pos) => {
        const lat = Number(pos?.coords?.latitude);
        const lon = Number(pos?.coords?.longitude);
        if (!Number.isFinite(lat) || !Number.isFinite(lon)) {
          resolve({
            granted: true,
            coordinate: null,
            statusMessage: 'GPS reading incomplete — using Balasore Town reference.',
          });
          return;
        }
        resolve({
          granted: true,
          coordinate: {
            latitude: lat,
            longitude: lon,
            accuracyMeters:
              typeof pos?.coords?.accuracy === 'number' ? Math.round(pos.coords.accuracy) : undefined,
            updatedAt: pos?.timestamp ?? Date.now(),
          },
          statusMessage: `Live GPS locked (${lat.toFixed(4)}°N, ${lon.toFixed(4)}°E)`,
        });
      },
      () => {
        resolve({
          granted: false,
          coordinate: null,
          statusMessage: 'GPS fix timed out — showing distances from Balasore Town.',
        });
      },
      {
        enableHighAccuracy: true,
        timeout: 6000,
        maximumAge: 30000,
      }
    );
  });
}

/**
 * Returns dynamically sorted hotspots with recalculated GPS distances from the active origin.
 */
export function sortHotspotsByGpsOrigin(
  hotspots: TouristHotspot[],
  origin?: GpsCoordinate | null
): TouristHotspot[] {
  const ref = origin ?? BALASORE_TOWN_COORDINATE;
  return hotspots
    .map((spot) => ({
      ...spot,
      distanceKm: computeHaversineDistanceKm(
        ref.latitude,
        ref.longitude,
        spot.latitude,
        spot.longitude
      ),
    }))
    .sort((a, b) => a.distanceKm - b.distanceKm);
}
