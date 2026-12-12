import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Animated,
  Easing,
  Image,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { BottomTabNavigationProp } from '@react-navigation/bottom-tabs';
import { CompositeNavigationProp } from '@react-navigation/native';
import { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { openGoogleMapsDirections } from '../components/BalasoreTourismHotspotsMapList';
import { DashboardStackParamList, RootTabParamList } from '../navigation/RootNavigator';
import {
  enrichHotspotWithHistory,
  FALLBACK_HOTSPOTS,
  FALLBACK_NEWS,
  FALLBACK_WEATHER,
  fetchBalasoreDashboardBundle,
} from '../services/balasoreApi';
import { requestAndGetCurrentGpsLocation } from '../services/gpsLocationService';
import { CoastalColors, platformCardShadow, Radii, Spacing } from '../theme/theme';
import {
  AlertSeverity,
  BalasoreDashboardBundle,
  GpsCoordinate,
  HotspotCategory,
  TouristHotspot,
} from '../types/balasore';

type DashboardNavProp = CompositeNavigationProp<
  NativeStackNavigationProp<DashboardStackParamList, 'DashboardHome'>,
  BottomTabNavigationProp<RootTabParamList>
>;

interface Props {
  navigation: DashboardNavProp;
}

function getAlertTheme(severity: AlertSeverity) {
  switch (severity) {
    case 'CRITICAL':
      return {
        bg: CoastalColors.dangerSoft,
        border: CoastalColors.danger,
        text: CoastalColors.danger,
        icon: 'warning' as const,
      };
    case 'WARNING':
      return {
        bg: CoastalColors.amberSoft,
        border: CoastalColors.amber,
        text: CoastalColors.amber,
        icon: 'thunderstorm' as const,
      };
    default:
      return {
        bg: CoastalColors.primarySoft,
        border: CoastalColors.primary,
        text: CoastalColors.primaryDeep,
        icon: 'water' as const,
      };
  }
}

export function BalasoreDashboardScreen({ navigation }: Props) {
  const [userCoord, setUserCoord] = useState<GpsCoordinate | null>(null);
  const [gpsLabel, setGpsLabel] = useState('Tap for GPS');
  const [selectedCategory, setSelectedCategory] = useState<HotspotCategory>('All');
  const [selectedForecastDayIdx, setSelectedForecastDayIdx] = useState(0);
  const [refreshing, setRefreshing] = useState(false);
  const liveDotPulse = useRef(new Animated.Value(1)).current;
  const forecastSlideAnim = useRef(new Animated.Value(0)).current;
  const [bundle, setBundle] = useState<BalasoreDashboardBundle>(() => ({
    weather: FALLBACK_WEATHER,
    topHotspots: FALLBACK_HOTSPOTS.slice(0, 6).map(enrichHotspotWithHistory),
    headlines: FALLBACK_NEWS.slice(0, 3),
    isWeatherLive: false,
    isHotspotsLive: false,
    firebaseSyncActive: false,
    lastSyncedAt: new Date().toISOString(),
  }));

  useEffect(() => {
    const pulseLoop = Animated.loop(
      Animated.sequence([
        Animated.timing(liveDotPulse, {
          toValue: 1.45,
          duration: 900,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
        Animated.timing(liveDotPulse, {
          toValue: 1,
          duration: 900,
          easing: Easing.inOut(Easing.ease),
          useNativeDriver: true,
        }),
      ])
    );
    pulseLoop.start();
    Animated.timing(forecastSlideAnim, {
      toValue: 1,
      duration: 280,
      easing: Easing.out(Easing.cubic),
      useNativeDriver: true,
    }).start();
    return () => {
      pulseLoop.stop();
    };
  }, [forecastSlideAnim, liveDotPulse]);

  const loadDashboard = useCallback(async (coordOverride?: GpsCoordinate | null) => {
    setRefreshing(true);
    try {
      let activeCoord = coordOverride ?? userCoord;
      if (!activeCoord) {
        const gps = await requestAndGetCurrentGpsLocation();
        if (gps.coordinate) {
          activeCoord = gps.coordinate;
          setUserCoord(gps.coordinate);
          setGpsLabel(`GPS ${gps.coordinate.latitude.toFixed(2)}°N, ${gps.coordinate.longitude.toFixed(2)}°E`);
        } else {
          setGpsLabel('Balasore Center');
        }
      }
      const next = await fetchBalasoreDashboardBundle(activeCoord);
      setBundle(next);
    } finally {
      setRefreshing(false);
    }
  }, [userCoord]);

  useEffect(() => {
    loadDashboard();
  }, [loadDashboard]);

  const handleEnableGps = async () => {
    const gps = await requestAndGetCurrentGpsLocation();
    if (gps.coordinate) {
      setUserCoord(gps.coordinate);
      setGpsLabel(`GPS ${gps.coordinate.latitude.toFixed(2)}°N, ${gps.coordinate.longitude.toFixed(2)}°E`);
      await loadDashboard(gps.coordinate);
    } else {
      setGpsLabel(gps.granted ? 'GPS Unavailable' : 'Enable GPS');
    }
  };

  const openHotspotDetail = (hotspot: TouristHotspot) => {
    navigation.navigate('HotspotDetail', { hotspot, userCoordinate: userCoord });
  };

  const { weather, topHotspots, headlines } = bundle;

  const hotspotCategories = useMemo<HotspotCategory[]>(() => {
    const present = new Set<HotspotCategory>(['All']);
    topHotspots.forEach((spot) => present.add(spot.category));
    const ordered: HotspotCategory[] = ['All', 'Beach', 'Temple', 'Picnic', 'Wildlife', 'Heritage', 'Festival'];
    return ordered.filter((cat) => cat === 'All' || present.has(cat));
  }, [topHotspots]);

  const filteredHotspots = useMemo(() => {
    if (selectedCategory === 'All') {
      return topHotspots;
    }
    return topHotspots.filter((spot) => spot.category === selectedCategory);
  }, [selectedCategory, topHotspots]);

  const tideWindowSummary = useMemo(() => {
    const nextEvent = weather.upcomingTides?.[0];
    const isLow = nextEvent ? nextEvent.type === 'LOW' : true;
    const progressPct = nextEvent
      ? Math.min(92, Math.max(20, Math.round((nextEvent.recessionKm / 5.0) * 100)))
      : 64;
    return {
      isLow,
      progressPct,
      statusText: isLow
        ? `Low Tide Window • ${nextEvent ? `${nextEvent.recessionKm.toFixed(1)} km seabed walk` : 'Safe Coastal Walk'}`
        : `High Tide Approaching • Next Low ${weather.nextLowTideTime}`,
    };
  }, [weather]);

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      refreshControl={
        <RefreshControl
          refreshing={refreshing}
          onRefresh={() => loadDashboard(userCoord)}
          tintColor={CoastalColors.primary}
          colors={[CoastalColors.primary]}
        />
      }
      showsVerticalScrollIndicator={false}
    >
      {/* Status & GPS Header Strip */}
      <View style={styles.topStatusRow}>
        <View style={styles.liveStatusPill}>
          <Animated.View
            style={[
              styles.statusDot,
              {
                backgroundColor: bundle.isWeatherLive ? CoastalColors.emerald : CoastalColors.amber,
                transform: [{ scale: liveDotPulse }],
              },
            ]}
          />
          <Text style={styles.liveStatusText}>
            {bundle.isWeatherLive ? 'OPENWEATHERMAP LIVE' : 'BALASORE TELEMETRY'}
            {bundle.dailySync?.isSynced ? ` • ${bundle.dailySync.scheduleLabel.toUpperCase()}` : ''}
            {bundle.firebaseSyncActive ? ' • FIREBASE' : ''}
          </Text>
        </View>

        <Pressable
          onPress={handleEnableGps}
          style={styles.gpsChip}
          accessibilityRole="button"
          accessibilityLabel="Update GPS location for nearby Balasore tourism spots"
          testID="dashboard_gps_button"
        >
          <Ionicons
            name={userCoord ? 'navigate-circle' : 'locate-outline'}
            size={14}
            color={userCoord ? CoastalColors.emerald : CoastalColors.primary}
          />
          <Text style={styles.gpsChipText}>{gpsLabel}</Text>
        </Pressable>
      </View>

      {/* Real-Time OpenWeatherMap Hero Card */}
      <View style={[styles.weatherHeroCard, platformCardShadow(4)]}>
        <View style={styles.weatherHeroTop}>
          <View style={styles.weatherLocationCol}>
            <Text style={styles.weatherEyebrow}>BALASORE REAL-TIME WEATHER</Text>
            <Text style={styles.weatherLocationText}>{weather.location}</Text>
          </View>
          <Pressable
            onPress={() => navigation.navigate('WeatherTab')}
            style={styles.weatherLinkBtn}
            accessibilityRole="button"
            accessibilityLabel="Open detailed weather and Chandipur tide alerts"
            testID="dashboard_open_weather_tab"
          >
            <Text style={styles.weatherLinkText}>All Alerts</Text>
            <Ionicons name="chevron-forward" size={14} color="#7DD3FC" />
          </Pressable>
        </View>

        <View style={styles.tempMetricsRow}>
          <Text style={styles.tempLarge}>{weather.temperatureC}°C</Text>
          <View style={styles.conditionCol}>
            <Text style={styles.conditionHeadline}>{weather.condition}</Text>
            <Text style={styles.feelsLikeSub}>
              Feels {weather.feelsLikeC}°C • Wind {weather.windSpeedKmh} km/h {weather.windDirection}
            </Text>
          </View>
        </View>

        <View style={styles.weatherStatPills}>
          <View style={styles.statBox}>
            <Text style={styles.statLabel}>HUMIDITY</Text>
            <Text style={styles.statVal}>{weather.humidityPercent}%</Text>
          </View>
          <View style={styles.statBox}>
            <Text style={styles.statLabel}>RAIN (1H)</Text>
            <Text style={styles.statVal}>{weather.rainfall1hMm.toFixed(1)} mm</Text>
          </View>
          <View style={styles.statBox}>
            <Text style={styles.statLabel}>LOW TIDE</Text>
            <Text style={styles.statVal}>{weather.nextLowTideTime}</Text>
          </View>
        </View>

        {/* Compact 5-Day Forecast Strip */}
        {weather.dailyForecast && weather.dailyForecast.length > 0 && (
          <Animated.View
            style={[
              styles.compactForecastWrap,
              {
                opacity: forecastSlideAnim,
                transform: [
                  {
                    translateY: forecastSlideAnim.interpolate({
                      inputRange: [0, 1],
                      outputRange: [12, 0],
                    }),
                  },
                ],
              },
            ]}
            testID="dashboard_compact_forecast_strip"
          >
            <View style={styles.compactForecastRow}>
              {weather.dailyForecast.slice(0, 5).map((day, idx) => {
                const isSelected = idx === Math.min(selectedForecastDayIdx, weather.dailyForecast!.length - 1);
                const condLower = day.condition.toLowerCase();
                const iconName =
                  condLower.includes('thunder') || condLower.includes('storm')
                    ? 'thunderstorm-outline'
                    : condLower.includes('rain') || condLower.includes('shower') || day.precipProbabilityPercent >= 55
                      ? 'rainy-outline'
                      : condLower.includes('cloud')
                        ? 'partly-sunny-outline'
                        : 'sunny-outline';
                return (
                  <Pressable
                    key={day.id}
                    onPress={() => setSelectedForecastDayIdx(idx)}
                    style={[
                      styles.compactForecastChip,
                      isSelected && styles.compactForecastChipActive,
                    ]}
                    accessibilityRole="button"
                    accessibilityLabel={`${day.dayName} forecast ${day.condition}, high ${day.tempMaxC} low ${day.tempMinC}`}
                    testID={`dashboard_forecast_day_${idx}`}
                  >
                    <Text style={styles.compactForecastDay}>{day.dayName}</Text>
                    <Ionicons
                      name={iconName}
                      size={16}
                      color={isSelected ? '#7DD3FC' : '#E0F2FE'}
                    />
                    <Text style={styles.compactForecastTemp}>
                      {day.tempMaxC}°/{day.tempMinC}°
                    </Text>
                    <Text style={styles.compactForecastRain}>
                      {day.precipProbabilityPercent}%
                    </Text>
                  </Pressable>
                );
              })}
            </View>
            {(() => {
              const activeDay = weather.dailyForecast[
                Math.min(selectedForecastDayIdx, weather.dailyForecast.length - 1)
              ];
              return activeDay ? (
                <Text style={styles.compactForecastNote} numberOfLines={1}>
                  {activeDay.dayName}: {activeDay.condition} • Rain {activeDay.precipProbabilityPercent}% • Wind {activeDay.windSpeedKmh} km/h
                </Text>
              ) : null;
            })()}
          </Animated.View>
        )}

        {/* Coastal Tide Window Progress Strip */}
        <View style={styles.tideWindowStrip}>
          <View style={styles.tideWindowHeader}>
            <View style={styles.tideWindowTitleRow}>
              <Ionicons
                name={tideWindowSummary.isLow ? 'walk-outline' : 'water-outline'}
                size={13}
                color="#7DD3FC"
              />
              <Text style={styles.tideWindowLabel}>{tideWindowSummary.statusText}</Text>
            </View>
            <Text style={styles.tideWindowNext}>High {weather.nextHighTideTime}</Text>
          </View>
          <View style={styles.tideProgressTrack}>
            <View
              style={[
                styles.tideProgressFill,
                {
                  width: `${tideWindowSummary.progressPct}%`,
                  backgroundColor: tideWindowSummary.isLow ? '#34D399' : '#FBBF24',
                },
              ]}
            />
          </View>
        </View>
      </View>

      {/* Active OpenWeatherMap Weather Alerts */}
      <View style={styles.sectionBlock}>
        <View style={styles.sectionHeaderRow}>
          <View style={styles.sectionTitleGroup}>
            <Ionicons name="warning-outline" size={18} color={CoastalColors.danger} />
            <Text style={styles.sectionTitle}>Real-Time Weather Alerts</Text>
          </View>
          <Text style={styles.sectionBadge}>{weather.alerts.length} active</Text>
        </View>

        {weather.alerts.map((alert) => {
          const theme = getAlertTheme(alert.severity);
          return (
            <View
              key={alert.id}
              style={[
                styles.alertCard,
                platformCardShadow(2),
                { backgroundColor: theme.bg, borderLeftColor: theme.border },
              ]}
              testID={`dashboard_alert_${alert.id}`}
            >
              <View style={styles.alertMetaRow}>
                <Ionicons name={theme.icon} size={16} color={theme.text} />
                <Text style={[styles.alertSeverityText, { color: theme.text }]}>
                  {alert.severity}
                </Text>
                <Text style={styles.alertIssuedText}>{alert.issuedAt}</Text>
              </View>
              <Text style={styles.alertHeadline}>{alert.title}</Text>
              <Text style={styles.alertBody}>{alert.message}</Text>
              <Text style={styles.alertActionText}>Safety: {alert.recommendedAction}</Text>
            </View>
          );
        })}
      </View>

      {/* Top Tourism Spots in Balasore with Dynamic Location Data & Descriptions */}
      <View style={styles.sectionBlock}>
        <View style={styles.sectionHeaderRow}>
          <View style={styles.sectionTitleGroup}>
            <Ionicons name="compass-outline" size={19} color={CoastalColors.primary} />
            <Text style={styles.sectionTitle}>Top Balasore Tourism Spots</Text>
          </View>
          <Pressable
            onPress={() => navigation.navigate('HotspotsTab')}
            accessibilityRole="button"
            accessibilityLabel="Open interactive Balasore tourism map"
            testID="dashboard_open_map_tab"
          >
            <Text style={styles.seeAllText}>Interactive Map →</Text>
          </Pressable>
        </View>

        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          contentContainerStyle={styles.filterChipsRow}
        >
          {hotspotCategories.map((category) => {
            const active = selectedCategory === category;
            return (
              <Pressable
                key={category}
                onPress={() => setSelectedCategory(category)}
                style={({ pressed }) => [
                  styles.filterChip,
                  active && styles.filterChipActive,
                  pressed && styles.pressedFade,
                ]}
                accessibilityRole="button"
                accessibilityState={{ selected: active }}
                testID={`dashboard_filter_${category.toLowerCase()}`}
              >
                <Text style={[styles.filterChipText, active && styles.filterChipTextActive]}>
                  {category}
                </Text>
              </Pressable>
            );
          })}
        </ScrollView>

        {filteredHotspots.length === 0 ? (
          <View style={[styles.emptyFilterCard, platformCardShadow(1)]}>
            <Ionicons name="compass-outline" size={28} color={CoastalColors.primary} />
            <Text style={styles.emptyFilterTitle}>No spots in {selectedCategory}</Text>
            <Text style={styles.emptyFilterBody}>
              Explore all Balasore coastal beaches, ancient temples, and forest reserves.
            </Text>
            <Pressable
              onPress={() => setSelectedCategory('All')}
              style={({ pressed }) => [styles.emptyResetBtn, pressed && styles.pressedFade]}
              accessibilityRole="button"
            >
              <Text style={styles.emptyResetBtnText}>Show All Spots</Text>
            </Pressable>
          </View>
        ) : (
          filteredHotspots.map((spot) => (
          <Pressable
            key={spot.id}
            onPress={() => openHotspotDetail(spot)}
            android_ripple={{ color: CoastalColors.primarySoft }}
            style={({ pressed }) => [styles.spotCard, platformCardShadow(3), pressed && styles.pressedFade]}
            accessibilityRole="button"
            accessibilityLabel={`${spot.name}, ${spot.distanceKm} km away`}
            testID={`dashboard_hotspot_${spot.id}`}
          >
            <Image
              source={{ uri: spot.imageUrl }}
              style={styles.spotImage}
              resizeMode="cover"
            />
            <View style={styles.spotBody}>
              <View style={styles.spotTitleRow}>
                <View style={[styles.catBadge, { backgroundColor: spot.accentColor }]}>
                  <Text style={styles.catBadgeText}>{spot.category}</Text>
                </View>
                <Text style={styles.distanceBadge}>
                  {spot.distanceKm} km {userCoord ? 'from GPS' : 'from BLS'}
                </Text>
                <View style={styles.ratingBox}>
                  <Ionicons name="star" size={12} color={CoastalColors.amber} />
                  <Text style={styles.ratingNum}>{spot.rating.toFixed(1)}</Text>
                </View>
              </View>

              <Text style={styles.spotTitle} numberOfLines={1}>
                {spot.name}
              </Text>
              <Text style={styles.spotOdia} numberOfLines={1}>
                {spot.odiaName} • {spot.timings}
              </Text>
              <Text style={styles.spotDesc} numberOfLines={2}>
                {spot.historicalDescription || spot.shortDescription}
              </Text>

              <View style={styles.spotActions}>
                <Pressable
                  onPress={() => openHotspotDetail(spot)}
                  style={styles.spotDetailsBtn}
                  accessibilityRole="button"
                  accessibilityLabel={`Read historical details for ${spot.name}`}
                >
                  <Text style={styles.spotDetailsBtnText}>History & Map</Text>
                </Pressable>
                <Pressable
                  onPress={() => openGoogleMapsDirections(spot, userCoord)}
                  style={styles.spotNavBtn}
                  accessibilityRole="button"
                  accessibilityLabel={`Navigate to ${spot.name}`}
                  testID={`dashboard_directions_${spot.id}`}
                >
                  <Ionicons name="navigate" size={14} color={CoastalColors.white} />
                  <Text style={styles.spotNavBtnText}>Get Directions</Text>
                </Pressable>
              </View>
            </View>
          </Pressable>
          ))
        )}
      </View>

      {/* Latest Balasore District Headlines Strip */}
      <View style={styles.sectionBlock}>
        <View style={styles.sectionHeaderRow}>
          <View style={styles.sectionTitleGroup}>
            <Ionicons name="newspaper-outline" size={18} color={CoastalColors.primaryDeep} />
            <Text style={styles.sectionTitle}>Balasore News Brief</Text>
          </View>
          <Pressable
            onPress={() => navigation.navigate('NewsTab')}
            accessibilityRole="button"
            accessibilityLabel="Open full Balasore local news feed"
            testID="dashboard_open_news_tab"
          >
            <Text style={styles.seeAllText}>All News →</Text>
          </Pressable>
        </View>

        {headlines.map((item) => (
          <View key={item.id} style={[styles.newsMiniCard, platformCardShadow(2)]}>
            <View style={styles.newsMiniMeta}>
              <Text style={styles.newsCategoryTag}>{item.category}</Text>
              <Text style={styles.newsTimeTag}>{item.publishedAt}</Text>
            </View>
            <Text style={styles.newsMiniTitle} numberOfLines={2}>
              {item.title}
            </Text>
            <Text style={styles.newsSourceTag}>{item.source}</Text>
          </View>
        ))}
      </View>
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: CoastalColors.background,
  },
  content: {
    padding: Spacing.lg,
    paddingBottom: Spacing.xxl,
    gap: Spacing.lg,
  },
  topStatusRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: Spacing.sm,
    flexWrap: 'wrap',
  },
  liveStatusPill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.pill,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    paddingHorizontal: 10,
    paddingVertical: 5,
  },
  statusDot: {
    width: 7,
    height: 7,
    borderRadius: 4,
  },
  liveStatusText: {
    fontSize: 10,
    fontWeight: '800',
    letterSpacing: 0.5,
    color: CoastalColors.textPrimary,
  },
  gpsChip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.pill,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    paddingHorizontal: 10,
    minHeight: 32,
  },
  gpsChipText: {
    fontSize: 11,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  weatherHeroCard: {
    backgroundColor: CoastalColors.primaryDeep,
    borderRadius: Radii.lg,
    padding: Spacing.lg,
    gap: Spacing.md,
  },
  weatherHeroTop: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'flex-start',
    gap: Spacing.sm,
  },
  weatherLocationCol: {
    flex: 1,
  },
  weatherEyebrow: {
    fontSize: 10,
    fontWeight: '800',
    letterSpacing: 0.9,
    color: '#7DD3FC',
  },
  weatherLocationText: {
    fontSize: 13.5,
    fontWeight: '700',
    color: CoastalColors.white,
    marginTop: 2,
  },
  weatherLinkBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 2,
    paddingVertical: 4,
    paddingHorizontal: 8,
    borderRadius: Radii.pill,
    backgroundColor: 'rgba(255,255,255,0.12)',
  },
  weatherLinkText: {
    fontSize: 11.5,
    fontWeight: '700',
    color: '#7DD3FC',
  },
  tempMetricsRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: Spacing.md,
  },
  tempLarge: {
    fontSize: 40,
    fontWeight: '800',
    color: CoastalColors.white,
  },
  conditionCol: {
    flex: 1,
    gap: 2,
  },
  conditionHeadline: {
    fontSize: 15,
    fontWeight: '700',
    color: CoastalColors.white,
  },
  feelsLikeSub: {
    fontSize: 12.5,
    color: 'rgba(255,255,255,0.85)',
  },
  weatherStatPills: {
    flexDirection: 'row',
    gap: Spacing.sm,
  },
  statBox: {
    flex: 1,
    backgroundColor: 'rgba(255,255,255,0.12)',
    borderRadius: Radii.sm,
    padding: Spacing.sm,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.18)',
  },
  statLabel: {
    fontSize: 9.5,
    fontWeight: '700',
    color: '#BAE6FD',
  },
  statVal: {
    fontSize: 12.5,
    fontWeight: '800',
    color: CoastalColors.white,
    marginTop: 2,
  },
  compactForecastWrap: {
    backgroundColor: 'rgba(255,255,255,0.09)',
    borderRadius: Radii.md,
    padding: Spacing.sm,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.16)',
    gap: 6,
  },
  compactForecastRow: {
    flexDirection: 'row',
    gap: 6,
  },
  compactForecastChip: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    paddingVertical: 7,
    paddingHorizontal: 3,
    borderRadius: Radii.sm,
    backgroundColor: 'rgba(255,255,255,0.08)',
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.12)',
    gap: 3,
  },
  compactForecastChipActive: {
    backgroundColor: 'rgba(125,211,252,0.22)',
    borderColor: '#7DD3FC',
  },
  compactForecastDay: {
    fontSize: 10.5,
    fontWeight: '700',
    color: '#E0F2FE',
  },
  compactForecastTemp: {
    fontSize: 11,
    fontWeight: '800',
    color: CoastalColors.white,
  },
  compactForecastRain: {
    fontSize: 9.5,
    fontWeight: '700',
    color: '#BAE6FD',
  },
  compactForecastNote: {
    fontSize: 11,
    fontWeight: '600',
    color: '#E0F2FE',
    textAlign: 'center',
  },
  sectionBlock: {
    gap: Spacing.sm,
  },
  sectionHeaderRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  sectionTitleGroup: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  sectionTitle: {
    fontSize: 16.5,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  sectionBadge: {
    fontSize: 11.5,
    fontWeight: '700',
    color: CoastalColors.danger,
  },
  seeAllText: {
    fontSize: 12.5,
    fontWeight: '700',
    color: CoastalColors.primary,
  },
  alertCard: {
    borderRadius: Radii.md,
    borderLeftWidth: 4,
    padding: Spacing.md,
    gap: 4,
  },
  alertMetaRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  alertSeverityText: {
    fontSize: 11,
    fontWeight: '800',
    letterSpacing: 0.6,
  },
  alertIssuedText: {
    marginLeft: 'auto',
    fontSize: 11,
    color: CoastalColors.textMuted,
  },
  alertHeadline: {
    fontSize: 14.5,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  alertBody: {
    fontSize: 13,
    lineHeight: 18,
    color: CoastalColors.textSecondary,
  },
  alertActionText: {
    fontSize: 12,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
    marginTop: 2,
  },
  spotCard: {
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    overflow: 'hidden',
  },
  spotImage: {
    width: '100%',
    height: 138,
    backgroundColor: CoastalColors.surfaceSubtle,
  },
  spotBody: {
    padding: Spacing.md,
    gap: 5,
  },
  spotTitleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  catBadge: {
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: Radii.pill,
  },
  catBadgeText: {
    fontSize: 10.5,
    fontWeight: '800',
    color: CoastalColors.white,
  },
  distanceBadge: {
    fontSize: 11.5,
    fontWeight: '700',
    color: CoastalColors.primaryDeep,
  },
  ratingBox: {
    marginLeft: 'auto',
    flexDirection: 'row',
    alignItems: 'center',
    gap: 3,
    backgroundColor: CoastalColors.amberSoft,
    paddingHorizontal: 7,
    paddingVertical: 2,
    borderRadius: Radii.pill,
  },
  ratingNum: {
    fontSize: 11.5,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  spotTitle: {
    fontSize: 15.5,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  spotOdia: {
    fontSize: 11.5,
    fontWeight: '600',
    color: CoastalColors.textMuted,
  },
  spotDesc: {
    fontSize: 12.5,
    lineHeight: 18,
    color: CoastalColors.textSecondary,
  },
  spotActions: {
    flexDirection: 'row',
    gap: Spacing.sm,
    marginTop: 6,
  },
  spotDetailsBtn: {
    paddingHorizontal: 14,
    minHeight: 42,
    borderRadius: Radii.sm,
    backgroundColor: CoastalColors.primarySoft,
    alignItems: 'center',
    justifyContent: 'center',
  },
  spotDetailsBtnText: {
    fontSize: 12.5,
    fontWeight: '700',
    color: CoastalColors.primaryDeep,
  },
  spotNavBtn: {
    flex: 1,
    minHeight: 42,
    borderRadius: Radii.sm,
    backgroundColor: CoastalColors.primary,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
  },
  spotNavBtnText: {
    fontSize: 12.5,
    fontWeight: '800',
    color: CoastalColors.white,
  },
  newsMiniCard: {
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.md,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: Spacing.md,
    gap: 4,
  },
  newsMiniMeta: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  newsCategoryTag: {
    fontSize: 11,
    fontWeight: '800',
    color: CoastalColors.primary,
  },
  newsTimeTag: {
    fontSize: 11,
    color: CoastalColors.textMuted,
  },
  newsMiniTitle: {
    fontSize: 14,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
    lineHeight: 19,
  },
  newsSourceTag: {
    fontSize: 11.5,
    color: CoastalColors.textSecondary,
  },
  tideWindowStrip: {
    backgroundColor: 'rgba(255,255,255,0.10)',
    borderRadius: Radii.sm,
    paddingHorizontal: Spacing.sm + 2,
    paddingVertical: Spacing.sm,
    gap: 6,
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.14)',
  },
  tideWindowHeader: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: 8,
  },
  tideWindowTitleRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    flex: 1,
  },
  tideWindowLabel: {
    fontSize: 11,
    fontWeight: '700',
    color: CoastalColors.white,
    flexShrink: 1,
  },
  tideWindowNext: {
    fontSize: 10.5,
    fontWeight: '700',
    color: '#BAE6FD',
  },
  tideProgressTrack: {
    height: 5,
    borderRadius: Radii.pill,
    backgroundColor: 'rgba(255,255,255,0.18)',
    overflow: 'hidden',
  },
  tideProgressFill: {
    height: '100%',
    borderRadius: Radii.pill,
  },
  filterChipsRow: {
    gap: Spacing.sm,
    paddingVertical: 2,
  },
  filterChip: {
    minHeight: 36,
    paddingHorizontal: 14,
    borderRadius: Radii.pill,
    backgroundColor: CoastalColors.surface,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    alignItems: 'center',
    justifyContent: 'center',
  },
  filterChipActive: {
    backgroundColor: CoastalColors.primary,
    borderColor: CoastalColors.primary,
  },
  filterChipText: {
    fontSize: 12,
    fontWeight: '700',
    color: CoastalColors.textSecondary,
  },
  filterChipTextActive: {
    color: CoastalColors.white,
  },
  emptyFilterCard: {
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: Spacing.xl,
    alignItems: 'center',
    gap: 6,
  },
  emptyFilterTitle: {
    fontSize: 15,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
    marginTop: 4,
  },
  emptyFilterBody: {
    fontSize: 12.5,
    color: CoastalColors.textSecondary,
    textAlign: 'center',
    lineHeight: 18,
  },
  emptyResetBtn: {
    marginTop: 6,
    paddingHorizontal: 16,
    minHeight: 40,
    borderRadius: Radii.pill,
    backgroundColor: CoastalColors.primarySoft,
    alignItems: 'center',
    justifyContent: 'center',
  },
  emptyResetBtnText: {
    fontSize: 12.5,
    fontWeight: '800',
    color: CoastalColors.primaryDeep,
  },
  pressedFade: {
    opacity: 0.86,
  },
});
