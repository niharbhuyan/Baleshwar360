export type NewsCategory =
  | 'All'
  | 'Local News'
  | 'Weather'
  | 'Politics'
  | 'Events'
  | 'Sports'
  | 'Tourism'
  | 'Community Updates';

export interface NewsArticle {
  id: string;
  title: string;
  summary: string;
  source: string;
  category: Exclude<NewsCategory, 'All'>;
  publishedAt: string;
  url?: string;
  isBreaking?: boolean;
}

export type AlertSeverity = 'NORMAL' | 'ADVISORY' | 'WARNING' | 'CRITICAL';

export interface SevereWeatherAlert {
  id: string;
  severity: AlertSeverity;
  title: string;
  message: string;
  category: string;
  issuedAt: string;
  recommendedAction: string;
}

export type TideEventType = 'HIGH' | 'LOW';

export interface UpcomingTideEvent {
  id: string;
  type: TideEventType;
  label: string;
  timestampMs: number;
  dayLabel: string;
  time12: string;
  heightMeters: number;
  recessionKm: number;
  safeWalkNote: string;
}

export interface CompactForecastDay {
  id: string;
  dayName: string;
  condition: string;
  tempMaxC: number;
  tempMinC: number;
  precipProbabilityPercent: number;
  windSpeedKmh: number;
}

export interface BalasoreWeatherSnapshot {
  location: string;
  temperatureC: number;
  feelsLikeC: number;
  condition: string;
  humidityPercent: number;
  windSpeedKmh: number;
  windDirection: string;
  rainfall1hMm: number;
  nextHighTideTime: string;
  nextHighTideAlertTime: string;
  nextLowTideTime: string;
  nextLowTideAlertTime: string;
  upcomingTides: UpcomingTideEvent[];
  dailyForecast?: CompactForecastDay[];
  alerts: SevereWeatherAlert[];
  updatedAt: string;
}

export type HotspotCategory =
  | 'All'
  | 'Beach'
  | 'Temple'
  | 'Picnic'
  | 'Festival'
  | 'Wildlife'
  | 'Heritage';

export interface TouristHotspot {
  id: string;
  name: string;
  odiaName: string;
  category: Exclude<HotspotCategory, 'All'>;
  shortDescription: string;
  fullDescription: string;
  historicalDescription?: string;
  eraOrFounded?: string;
  distanceKm: number;
  rating: number;
  reviewCount?: number;
  tags?: string[];
  entryFee: string;
  timings: string;
  latitude: number;
  longitude: number;
  imageUrl: string;
  accentColor: string;
}

export interface GpsCoordinate {
  latitude: number;
  longitude: number;
  accuracyMeters?: number;
  updatedAt?: number;
}

export interface BalasoreDashboardBundle {
  weather: BalasoreWeatherSnapshot;
  topHotspots: TouristHotspot[];
  headlines: NewsArticle[];
  isWeatherLive: boolean;
  isHotspotsLive: boolean;
  firebaseSyncActive: boolean;
  dailySync?: {
    dateKey: string;
    scheduleLabel: string;
    isSynced: boolean;
  };
  lastSyncedAt: string;
}
