import React, { useEffect, useState } from 'react';
import {
  Image,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import MapView, { Marker, PROVIDER_GOOGLE } from 'react-native-maps';
import { openGoogleMapsDirections } from '../components/BalasoreTourismHotspotsMapList';
import { enrichHotspotWithHistory, submitHotspotRating } from '../services/balasoreApi';
import {
  computeHaversineDistanceKm,
  requestAndGetCurrentGpsLocation,
} from '../services/gpsLocationService';
import { CoastalColors, platformCardShadow, Radii, Spacing } from '../theme/theme';
import { GpsCoordinate, TouristHotspot } from '../types/balasore';

export interface HotspotDetailScreenProps {
  route: {
    params: {
      hotspot: TouristHotspot;
      userCoordinate?: GpsCoordinate | null;
    };
  };
}

export function HotspotDetailScreen({ route }: HotspotDetailScreenProps) {
  const hotspot = enrichHotspotWithHistory(route.params.hotspot);
  const [userCoord, setUserCoord] = useState<GpsCoordinate | null>(
    route.params.userCoordinate ?? null
  );
  const [liveRating, setLiveRating] = useState<number>(hotspot.rating);
  const [liveReviewCount, setLiveReviewCount] = useState<number>(hotspot.reviewCount ?? 120);
  const [selectedUserStars, setSelectedUserStars] = useState<number>(0);
  const [ratingStatus, setRatingStatus] = useState<string>('');
  const [submittingRating, setSubmittingRating] = useState<boolean>(false);

  const handleSubmitRating = async (stars: number) => {
    if (submittingRating) return;
    setSelectedUserStars(stars);
    setSubmittingRating(true);
    try {
      const res = await submitHotspotRating({
        hotspotId: hotspot.id,
        rating: stars,
        currentRating: liveRating,
        currentReviewCount: liveReviewCount,
      });
      setLiveRating(res.rating);
      setLiveReviewCount(res.reviewCount);
      setRatingStatus(
        res.syncedToServer
          ? `Rated ${stars}/5 • Saved (${res.reviewCount} reviews)`
          : `Rated ${stars}/5 • Recorded locally`
      );
    } finally {
      setSubmittingRating(false);
    }
  };

  useEffect(() => {
    if (userCoord) return;
    let active = true;
    requestAndGetCurrentGpsLocation().then((res) => {
      if (active && res.coordinate) {
        setUserCoord(res.coordinate);
      }
    });
    return () => {
      active = false;
    };
  }, [userCoord]);

  const liveDistanceKm = userCoord
    ? computeHaversineDistanceKm(
        userCoord.latitude,
        userCoord.longitude,
        hotspot.latitude,
        hotspot.longitude
      )
    : hotspot.distanceKm;

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      showsVerticalScrollIndicator={false}
    >
      <View style={[styles.heroWrap, platformCardShadow(4)]}>
        <Image source={{ uri: hotspot.imageUrl }} style={styles.heroImage} resizeMode="cover" />
        <View style={[styles.badge, { backgroundColor: hotspot.accentColor }]}>
          <Text style={styles.badgeText}>{hotspot.category.toUpperCase()}</Text>
        </View>
      </View>

      <View style={[styles.detailCard, platformCardShadow(3)]}>
        <Text style={styles.title}>{hotspot.name}</Text>
        {Boolean(hotspot.odiaName) && <Text style={styles.odiaName}>{hotspot.odiaName}</Text>}

        <View style={styles.infoGrid}>
          <View style={styles.infoTile}>
            <Ionicons name="navigate-outline" size={16} color={CoastalColors.primary} />
            <Text style={styles.infoLabel}>{userCoord ? 'From GPS' : 'Distance'}</Text>
            <Text style={styles.infoValue}>{liveDistanceKm} km</Text>
          </View>
          <View style={styles.infoTile}>
            <Ionicons name="ticket-outline" size={16} color={CoastalColors.emerald} />
            <Text style={styles.infoLabel}>Entry Fee</Text>
            <Text style={styles.infoValue}>{hotspot.entryFee}</Text>
          </View>
          <View style={styles.infoTile}>
            <Ionicons name="star" size={16} color={CoastalColors.amber} />
            <Text style={styles.infoLabel}>Rating ({liveReviewCount})</Text>
            <Text style={styles.infoValue}>{liveRating.toFixed(1)} / 5</Text>
          </View>
        </View>

        {Boolean(hotspot.tags && hotspot.tags.length > 0) && (
          <View style={styles.tagsWrap}>
            {(hotspot.tags || []).map((tag) => (
              <View key={tag} style={styles.tagPill}>
                <Text style={styles.tagPillText}>#{tag}</Text>
              </View>
            ))}
          </View>
        )}

        <View style={styles.timingBanner}>
          <Ionicons name="time-outline" size={18} color={CoastalColors.primaryDeep} />
          <Text style={styles.timingText}>Timings: {hotspot.timings}</Text>
        </View>

        <Text style={styles.description}>{hotspot.fullDescription}</Text>

        {Boolean(hotspot.historicalDescription) && (
          <View style={styles.historyCard}>
            <View style={styles.historyHeader}>
              <Ionicons name="book-outline" size={16} color={CoastalColors.amber} />
              <Text style={styles.historyTitle}>Historical Background</Text>
              {Boolean(hotspot.eraOrFounded) && (
                <Text style={styles.eraTag}>{hotspot.eraOrFounded}</Text>
              )}
            </View>
            <Text style={styles.historyText}>{hotspot.historicalDescription}</Text>
          </View>
        )}

        <View style={styles.rateCard}>
          <View style={styles.rateHeaderRow}>
            <Text style={styles.rateTitle}>Rate this Balasore Spot</Text>
            <Text style={styles.rateMeta}>{liveRating.toFixed(1)} ★ avg</Text>
          </View>
          <View style={styles.starsRow}>
            {[1, 2, 3, 4, 5].map((star) => {
              const filled = star <= selectedUserStars;
              return (
                <Pressable
                  key={star}
                  onPress={() => handleSubmitRating(star)}
                  disabled={submittingRating}
                  style={styles.starBtn}
                  accessibilityRole="button"
                  accessibilityLabel={`Rate ${star} out of 5 stars`}
                  testID={`rate_star_${star}`}
                >
                  <Ionicons
                    name={filled ? 'star' : 'star-outline'}
                    size={26}
                    color={filled ? CoastalColors.amber : CoastalColors.textMuted}
                  />
                </Pressable>
              );
            })}
          </View>
          {Boolean(ratingStatus) && <Text style={styles.rateStatusText}>{ratingStatus}</Text>}
        </View>

        <View style={styles.miniMapWrap}>
          <MapView
            provider={PROVIDER_GOOGLE}
            style={styles.miniMap}
            initialRegion={{
              latitude: hotspot.latitude,
              longitude: hotspot.longitude,
              latitudeDelta: 0.04,
              longitudeDelta: 0.04,
            }}
            showsUserLocation
            scrollEnabled={false}
            zoomEnabled={false}
            pitchEnabled={false}
            rotateEnabled={false}
          >
            <Marker
              coordinate={{ latitude: hotspot.latitude, longitude: hotspot.longitude }}
              title={hotspot.name}
              description={`${hotspot.category} • ${liveDistanceKm} km ${userCoord ? 'from you' : 'from Balasore'}`}
              pinColor={hotspot.accentColor}
            />
          </MapView>
          <View style={styles.coordsPill}>
            <Ionicons name="location" size={12} color={CoastalColors.primary} />
            <Text style={styles.coordsPillText}>
              {hotspot.latitude.toFixed(4)}°N, {hotspot.longitude.toFixed(4)}°E
            </Text>
          </View>
        </View>

        <Pressable
          onPress={() => openGoogleMapsDirections(hotspot, userCoord)}
          android_ripple={{ color: 'rgba(255,255,255,0.25)' }}
          style={({ pressed }) => [styles.navBtn, pressed && { opacity: 0.88 }]}
          accessibilityRole="button"
          accessibilityLabel={`Start GPS navigation to ${hotspot.name}`}
          testID={`detail_get_directions_${hotspot.id}`}
        >
          <Ionicons name="navigate" size={18} color={CoastalColors.white} />
          <Text style={styles.navBtnText}>
            {userCoord ? 'Start Turn-by-Turn GPS Navigation' : 'Get Directions'}
          </Text>
        </Pressable>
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
  miniMapWrap: {
    height: 170,
    borderRadius: Radii.md,
    overflow: 'hidden',
    borderWidth: 1,
    borderColor: CoastalColors.border,
    position: 'relative',
  },
  miniMap: {
    ...StyleSheet.absoluteFillObject,
  },
  coordsPill: {
    position: 'absolute',
    left: 10,
    bottom: 10,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    backgroundColor: 'rgba(255,255,255,0.94)',
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: Radii.pill,
  },
  coordsPillText: {
    fontSize: 11,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  heroWrap: {
    height: 230,
    borderRadius: Radii.lg,
    overflow: 'hidden',
    backgroundColor: CoastalColors.surfaceSubtle,
  },
  heroImage: {
    width: '100%',
    height: '100%',
  },
  badge: {
    position: 'absolute',
    left: 14,
    bottom: 14,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: Radii.pill,
  },
  badgeText: {
    color: CoastalColors.white,
    fontSize: 11,
    fontWeight: '800',
    letterSpacing: 0.6,
  },
  detailCard: {
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: Spacing.xl,
    gap: Spacing.md,
  },
  title: {
    fontSize: 22,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  odiaName: {
    fontSize: 14.5,
    fontWeight: '600',
    color: CoastalColors.primary,
    marginTop: -6,
  },
  infoGrid: {
    flexDirection: 'row',
    gap: Spacing.sm,
  },
  infoTile: {
    flex: 1,
    backgroundColor: CoastalColors.surfaceSubtle,
    borderRadius: Radii.sm,
    padding: Spacing.md,
    alignItems: 'center',
    gap: 3,
  },
  infoLabel: {
    fontSize: 11,
    color: CoastalColors.textMuted,
    fontWeight: '600',
  },
  infoValue: {
    fontSize: 13.5,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  timingBanner: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: CoastalColors.primarySoft,
    padding: Spacing.md,
    borderRadius: Radii.sm,
  },
  timingText: {
    flex: 1,
    fontSize: 13.5,
    fontWeight: '700',
    color: CoastalColors.primaryDeep,
  },
  description: {
    fontSize: 15,
    lineHeight: 23,
    color: CoastalColors.textSecondary,
  },
  historyCard: {
    backgroundColor: CoastalColors.amberSoft,
    borderRadius: Radii.md,
    borderWidth: 1,
    borderColor: '#FDE68A',
    padding: Spacing.md,
    gap: 6,
  },
  historyHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    flexWrap: 'wrap',
    gap: 6,
  },
  historyTitle: {
    fontSize: 13.5,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  eraTag: {
    marginLeft: 'auto',
    fontSize: 11,
    fontWeight: '700',
    color: CoastalColors.amber,
  },
  historyText: {
    fontSize: 13.5,
    lineHeight: 20,
    color: CoastalColors.textSecondary,
  },
  tagsWrap: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 6,
  },
  tagPill: {
    backgroundColor: CoastalColors.surfaceSubtle,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    borderRadius: Radii.pill,
    paddingHorizontal: 10,
    paddingVertical: 4,
  },
  tagPillText: {
    fontSize: 11.5,
    fontWeight: '600',
    color: CoastalColors.textSecondary,
  },
  rateCard: {
    backgroundColor: CoastalColors.surfaceSubtle,
    borderRadius: Radii.md,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: Spacing.md,
    gap: 8,
  },
  rateHeaderRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  rateTitle: {
    fontSize: 13.5,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  rateMeta: {
    fontSize: 12.5,
    fontWeight: '700',
    color: CoastalColors.amber,
  },
  starsRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
  },
  starBtn: {
    minWidth: 42,
    minHeight: 42,
    alignItems: 'center',
    justifyContent: 'center',
  },
  rateStatusText: {
    fontSize: 12,
    fontWeight: '700',
    color: CoastalColors.emerald,
  },
  navBtn: {
    marginTop: Spacing.xs,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: CoastalColors.primary,
    borderRadius: Radii.md,
    minHeight: 48,
  },
  navBtnText: {
    color: CoastalColors.white,
    fontSize: 15,
    fontWeight: '700',
  },
});
