import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Alert,
  FlatList,
  Image,
  Linking,
  Platform,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import MapView, { Callout, Marker, PROVIDER_GOOGLE, Region } from 'react-native-maps';
import {
  computeHaversineDistanceKm,
  requestAndGetCurrentGpsLocation,
} from '../services/gpsLocationService';
import { CoastalColors, platformCardShadow, Radii, Spacing } from '../theme/theme';
import { GpsCoordinate, HotspotCategory, TouristHotspot } from '../types/balasore';

export type TourismDisplayMode = 'split' | 'list' | 'map';

export interface BalasoreTourismHotspotsMapListProps {
  hotspots: TouristHotspot[];
  refreshing?: boolean;
  onRefresh?: () => void;
  onSelectHotspot?: (hotspot: TouristHotspot) => void;
  initialDisplayMode?: TourismDisplayMode;
  userCoordinate?: GpsCoordinate | null;
  onUserCoordinateChange?: (coord: GpsCoordinate) => void;
}

const HOTSPOT_CATEGORIES: HotspotCategory[] = [
  'All',
  'Beach',
  'Temple',
  'Picnic',
  'Festival',
  'Wildlife',
  'Heritage',
];

export const BALASORE_INITIAL_REGION: Region = {
  latitude: 21.4934,
  longitude: 86.9135,
  latitudeDelta: 0.48,
  longitudeDelta: 0.48,
};

function isValidCoordinate(lat: number, lon: number): boolean {
  return (
    Number.isFinite(lat) &&
    Number.isFinite(lon) &&
    lat >= -90 &&
    lat <= 90 &&
    lon >= -180 &&
    lon <= 180
  );
}

/**
 * Opens turn-by-turn GPS directions to a Balasore landmark in Google Maps (with Apple Maps / web fallback).
 */
export async function openGoogleMapsDirections(
  hotspot: TouristHotspot,
  originCoordinate?: GpsCoordinate | null
): Promise<void> {
  if (!isValidCoordinate(hotspot.latitude, hotspot.longitude)) {
    Alert.alert('Directions Unavailable', 'Invalid map coordinates for this landmark.');
    return;
  }

  const dest = `${hotspot.latitude.toFixed(6)},${hotspot.longitude.toFixed(6)}`;
  const hasOrigin =
    originCoordinate && isValidCoordinate(originCoordinate.latitude, originCoordinate.longitude);
  const originParam = hasOrigin
    ? `&origin=${originCoordinate!.latitude.toFixed(6)},${originCoordinate!.longitude.toFixed(6)}`
    : '';
  const encodedName = encodeURIComponent(`${hotspot.name}, Balasore, Odisha`);
  const webDirectionsUrl =
    `https://www.google.com/maps/dir/?api=1${originParam}&destination=${dest}&travelmode=driving`;

  const candidateUrls =
    Platform.OS === 'ios'
      ? [
          hasOrigin
            ? `comgooglemaps://?saddr=${originCoordinate!.latitude.toFixed(6)},${originCoordinate!.longitude.toFixed(6)}&daddr=${dest}&directionsmode=driving`
            : `comgooglemaps://?daddr=${dest}&directionsmode=driving`,
          hasOrigin
            ? `maps://?saddr=${originCoordinate!.latitude.toFixed(6)},${originCoordinate!.longitude.toFixed(6)}&daddr=${dest}&q=${encodedName}`
            : `maps://?daddr=${dest}&q=${encodedName}`,
          webDirectionsUrl,
        ]
      : [
          `google.navigation:q=${dest}&mode=d`,
          `geo:${dest}?q=${dest}(${encodedName})`,
          webDirectionsUrl,
        ];

  for (const url of candidateUrls) {
    try {
      const supported = await Linking.canOpenURL(url);
      if (supported) {
        await Linking.openURL(url);
        return;
      }
    } catch {
      // Try next fallback URL
    }
  }

  try {
    await Linking.openURL(webDirectionsUrl);
  } catch {
    Alert.alert(
      'Unable to Open Maps',
      'Please install Google Maps or a web browser to view turn-by-turn directions.'
    );
  }
}

function getCategoryIcon(category: TouristHotspot['category']): keyof typeof Ionicons.glyphMap {
  switch (category) {
    case 'Beach':
      return 'water';
    case 'Temple':
      return 'sparkles';
    case 'Picnic':
      return 'leaf';
    case 'Festival':
      return 'color-palette';
    case 'Wildlife':
      return 'paw';
    case 'Heritage':
      return 'business';
    default:
      return 'location';
  }
}

export function BalasoreTourismHotspotsMapList({
  hotspots,
  refreshing = false,
  onRefresh,
  onSelectHotspot,
  initialDisplayMode = 'split',
  userCoordinate = null,
  onUserCoordinateChange,
}: BalasoreTourismHotspotsMapListProps) {
  const mapRef = useRef<MapView | null>(null);
  const [selectedCategory, setSelectedCategory] = useState<HotspotCategory>('All');
  const [searchQuery, setSearchQuery] = useState('');
  const [displayMode, setDisplayMode] = useState<TourismDisplayMode>(initialDisplayMode);
  const [selectedSpotId, setSelectedSpotId] = useState<string>(hotspots[0]?.id ?? '');
  const [favorites, setFavorites] = useState<Record<string, boolean>>({});
  const [localGps, setLocalGps] = useState<GpsCoordinate | null>(userCoordinate);
  const [gpsStatus, setGpsStatus] = useState<string>(
    userCoordinate ? 'Live GPS Active' : 'Balasore Town Reference'
  );

  useEffect(() => {
    if (userCoordinate) {
      setLocalGps(userCoordinate);
      setGpsStatus(
        `GPS ${userCoordinate.latitude.toFixed(3)}°N, ${userCoordinate.longitude.toFixed(3)}°E`
      );
    }
  }, [userCoordinate]);

  const activeGps = userCoordinate ?? localGps;

  const filteredHotspots = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const mapped = hotspots
      .filter((spot) => {
        if (!isValidCoordinate(spot.latitude, spot.longitude)) return false;
        const catMatch = selectedCategory === 'All' || spot.category === selectedCategory;
        const queryMatch =
          !q ||
          spot.name.toLowerCase().includes(q) ||
          spot.odiaName.toLowerCase().includes(q) ||
          spot.shortDescription.toLowerCase().includes(q) ||
          (spot.historicalDescription || '').toLowerCase().includes(q) ||
          (spot.tags || []).some((t) => t.toLowerCase().includes(q)) ||
          spot.category.toLowerCase().includes(q);
        return catMatch && queryMatch;
      })
      .map((spot) =>
        activeGps
          ? {
              ...spot,
              distanceKm: computeHaversineDistanceKm(
                activeGps.latitude,
                activeGps.longitude,
                spot.latitude,
                spot.longitude
              ),
            }
          : spot
      );
    if (activeGps) {
      mapped.sort((a, b) => a.distanceKm - b.distanceKm);
    }
    return mapped;
  }, [hotspots, selectedCategory, searchQuery, activeGps]);

  const selectedSpot = useMemo(() => {
    return (
      filteredHotspots.find((item) => item.id === selectedSpotId) ||
      filteredHotspots[0] ||
      hotspots[0] ||
      null
    );
  }, [filteredHotspots, selectedSpotId, hotspots]);

  useEffect(() => {
    if (selectedSpot && selectedSpot.id !== selectedSpotId) {
      setSelectedSpotId(selectedSpot.id);
    }
  }, [selectedSpot, selectedSpotId]);

  const focusMarkerOnMap = useCallback((spot: TouristHotspot) => {
    setSelectedSpotId(spot.id);
    mapRef.current?.animateToRegion(
      {
        latitude: spot.latitude,
        longitude: spot.longitude,
        latitudeDelta: 0.08,
        longitudeDelta: 0.08,
      },
      420
    );
  }, []);

  const fitAllMarkers = useCallback(() => {
    if (!mapRef.current || filteredHotspots.length === 0) return;
    if (filteredHotspots.length === 1) {
      focusMarkerOnMap(filteredHotspots[0]);
      return;
    }
    mapRef.current.fitToCoordinates(
      filteredHotspots.map((spot) => ({
        latitude: spot.latitude,
        longitude: spot.longitude,
      })),
      {
        edgePadding: { top: 64, right: 48, bottom: 64, left: 48 },
        animated: true,
      }
    );
  }, [filteredHotspots, focusMarkerOnMap]);

  const recenterOnUserOrBalasore = useCallback(async () => {
    const gpsResult = await requestAndGetCurrentGpsLocation();
    setGpsStatus(gpsResult.statusMessage);
    if (gpsResult.coordinate) {
      setLocalGps(gpsResult.coordinate);
      onUserCoordinateChange?.(gpsResult.coordinate);
      mapRef.current?.animateToRegion(
        {
          latitude: gpsResult.coordinate.latitude,
          longitude: gpsResult.coordinate.longitude,
          latitudeDelta: 0.14,
          longitudeDelta: 0.14,
        },
        450
      );
      return;
    }
    mapRef.current?.animateToRegion(BALASORE_INITIAL_REGION, 450);
  }, [onUserCoordinateChange]);

  const toggleFavorite = useCallback((id: string) => {
    setFavorites((prev) => ({ ...prev, [id]: !prev[id] }));
  }, []);

  const renderFilterControls = () => (
    <View style={styles.controlsContainer}>
      <View style={styles.headerRow}>
        <View style={styles.headerTextWrap}>
          <Text style={styles.headerTitle}>Balasore Tourism Hotspots</Text>
          <Text style={styles.headerSubtitle}>
            {filteredHotspots.length} landmarks • {activeGps ? 'Live GPS distances' : gpsStatus}
          </Text>
        </View>

        <View style={styles.modeSwitch} accessibilityRole="tablist">
          {(['split', 'list', 'map'] as TourismDisplayMode[]).map((mode) => {
            const active = displayMode === mode;
            const icon: keyof typeof Ionicons.glyphMap =
              mode === 'split' ? 'albums' : mode === 'list' ? 'list' : 'map';
            const label = mode === 'split' ? 'Both' : mode === 'list' ? 'List' : 'Map';
            return (
              <Pressable
                key={mode}
                onPress={() => setDisplayMode(mode)}
                style={[styles.modeBtn, active && styles.modeBtnActive]}
                accessibilityRole="tab"
                accessibilityState={{ selected: active }}
                accessibilityLabel={`Show ${label} view`}
                testID={`tourism_mode_${mode}`}
              >
                <Ionicons
                  name={icon}
                  size={14}
                  color={active ? CoastalColors.white : CoastalColors.textSecondary}
                />
                <Text style={[styles.modeBtnText, active && styles.modeBtnTextActive]}>
                  {label}
                </Text>
              </Pressable>
            );
          })}
        </View>
      </View>

      <View style={styles.searchBar}>
        <Ionicons name="search" size={18} color={CoastalColors.textMuted} />
        <TextInput
          value={searchQuery}
          onChangeText={setSearchQuery}
          placeholder="Search Chandipur, Remuna, Panchalingeswar, Kuldiha…"
          placeholderTextColor={CoastalColors.textMuted}
          style={styles.searchInput}
          returnKeyType="search"
          accessibilityLabel="Search Balasore tourism hotspots"
          testID="tourism_search_input"
        />
        {searchQuery.length > 0 && (
          <Pressable
            onPress={() => setSearchQuery('')}
            hitSlop={10}
            accessibilityRole="button"
            accessibilityLabel="Clear search query"
          >
            <Ionicons name="close-circle" size={18} color={CoastalColors.textMuted} />
          </Pressable>
        )}
      </View>

      <ScrollView
        horizontal
        showsHorizontalScrollIndicator={false}
        contentContainerStyle={styles.chipsRow}
      >
        {HOTSPOT_CATEGORIES.map((category) => {
          const active = selectedCategory === category;
          return (
            <Pressable
              key={category}
              onPress={() => setSelectedCategory(category)}
              style={[styles.chip, active && styles.chipActive]}
              accessibilityRole="button"
              accessibilityState={{ selected: active }}
              accessibilityLabel={`Filter by ${category}`}
              testID={`tourism_category_${category.toLowerCase()}`}
            >
              <Text style={[styles.chipText, active && styles.chipTextActive]}>{category}</Text>
            </Pressable>
          );
        })}
      </ScrollView>
    </View>
  );

  const renderGoogleMapSection = (expanded: boolean) => (
    <View style={[styles.mapCard, expanded ? styles.mapCardExpanded : styles.mapCardSplit, platformCardShadow(4)]}>
      <MapView
        ref={mapRef}
        provider={PROVIDER_GOOGLE}
        style={styles.mapView}
        initialRegion={BALASORE_INITIAL_REGION}
        showsUserLocation
        showsMyLocationButton={false}
        showsCompass
        toolbarEnabled={false}
        onUserLocationChange={(event) => {
          const coord = event.nativeEvent?.coordinate;
          if (coord && isValidCoordinate(coord.latitude, coord.longitude)) {
            const nextCoord: GpsCoordinate = {
              latitude: coord.latitude,
              longitude: coord.longitude,
              updatedAt: Date.now(),
            };
            setLocalGps(nextCoord);
            onUserCoordinateChange?.(nextCoord);
          }
        }}
        testID="balasore_google_map"
      >
        {filteredHotspots.map((spot) => {
          const isSelected = selectedSpot?.id === spot.id;
          return (
            <Marker
              key={spot.id}
              coordinate={{ latitude: spot.latitude, longitude: spot.longitude }}
              title={spot.name}
              description={`${spot.category} • ${spot.distanceKm} km ${activeGps ? 'from you' : 'from Balasore'}`}
              pinColor={spot.accentColor}
              zIndex={isSelected ? 10 : 1}
              onPress={() => setSelectedSpotId(spot.id)}
              testID={`marker_${spot.id}`}
            >
              <View
                style={[
                  styles.customMarkerPin,
                  { backgroundColor: spot.accentColor },
                  isSelected && styles.customMarkerPinSelected,
                ]}
              >
                <Ionicons
                  name={getCategoryIcon(spot.category)}
                  size={isSelected ? 15 : 12}
                  color={CoastalColors.white}
                />
              </View>

              <Callout
                tooltip
                onPress={() => openGoogleMapsDirections(spot, activeGps)}
              >
                <View style={styles.calloutBubble}>
                  <Text style={styles.calloutTitle} numberOfLines={1}>
                    {spot.name}
                  </Text>
                  <Text style={styles.calloutMeta} numberOfLines={1}>
                    {spot.category} • ★ {spot.rating.toFixed(1)} • {spot.distanceKm} km
                  </Text>
                  <View style={styles.calloutCtaRow}>
                    <Ionicons name="navigate" size={12} color={CoastalColors.primary} />
                    <Text style={styles.calloutCtaText}>Tap for GPS Directions</Text>
                  </View>
                </View>
              </Callout>
            </Marker>
          );
        })}
      </MapView>

      {/* Floating Google Maps Badge & Quick GPS Controls */}
      <View style={styles.mapTopOverlay}>
        <View style={styles.mapBadge}>
          <Ionicons
            name={activeGps ? 'navigate-circle' : 'location'}
            size={14}
            color={activeGps ? CoastalColors.emerald : CoastalColors.primary}
          />
          <Text style={styles.mapBadgeText}>
            {activeGps ? `GPS Active • ${filteredHotspots.length} pins` : `Google Maps • ${filteredHotspots.length} pins`}
          </Text>
        </View>
        <View style={styles.mapControlsGroup}>
          <Pressable
            onPress={fitAllMarkers}
            style={styles.mapIconBtn}
            accessibilityRole="button"
            accessibilityLabel="Fit all Balasore landmarks on map"
            testID="map_fit_all_button"
          >
            <Ionicons name="scan-outline" size={16} color={CoastalColors.textPrimary} />
          </Pressable>
          <Pressable
            onPress={recenterOnUserOrBalasore}
            style={styles.mapIconBtn}
            accessibilityRole="button"
            accessibilityLabel="Center map on my GPS location"
            testID="map_recenter_button"
          >
            <Ionicons name="locate" size={16} color={activeGps ? CoastalColors.emerald : CoastalColors.primary} />
          </Pressable>
        </View>
      </View>

      {/* Active Landmark Quick Bar inside Expanded Map Mode */}
      {expanded && selectedSpot && (
        <View style={[styles.selectedMapOverlayCard, platformCardShadow(5)]}>
          <Image
            source={{ uri: selectedSpot.imageUrl }}
            style={styles.selectedMapThumb}
            resizeMode="cover"
          />
          <View style={styles.selectedMapBody}>
            <View style={styles.cardMetaTop}>
              <View style={[styles.categoryPill, { backgroundColor: selectedSpot.accentColor }]}>
                <Text style={styles.categoryPillText}>{selectedSpot.category}</Text>
              </View>
              <Text style={styles.coordsLabel}>
                {selectedSpot.latitude.toFixed(4)}°N, {selectedSpot.longitude.toFixed(4)}°E
              </Text>
            </View>
            <Text style={styles.cardTitle} numberOfLines={1}>
              {selectedSpot.name}
            </Text>
            <Text style={styles.cardDesc} numberOfLines={2}>
              {selectedSpot.shortDescription}
            </Text>
            <View style={styles.cardActionsRow}>
              {onSelectHotspot && (
                <Pressable
                  onPress={() => onSelectHotspot(selectedSpot)}
                  style={styles.secondaryActionBtn}
                  accessibilityRole="button"
                  accessibilityLabel={`View details for ${selectedSpot.name}`}
                >
                  <Text style={styles.secondaryActionText}>Details</Text>
                </Pressable>
              )}
              <Pressable
                onPress={() => openGoogleMapsDirections(selectedSpot, activeGps)}
                style={styles.directionsBtn}
                accessibilityRole="button"
                accessibilityLabel={`Get GPS directions to ${selectedSpot.name}`}
                testID={`map_directions_${selectedSpot.id}`}
              >
                <Ionicons name="navigate" size={14} color={CoastalColors.white} />
                <Text style={styles.directionsBtnText}>Get Directions</Text>
              </Pressable>
            </View>
          </View>
        </View>
      )}
    </View>
  );

  const renderHotspotCard = ({ item }: { item: TouristHotspot }) => {
    const isFav = Boolean(favorites[item.id]);
    const isSelected = selectedSpot?.id === item.id;

    return (
      <Pressable
        onPress={() => {
          focusMarkerOnMap(item);
          if (displayMode === 'list' && onSelectHotspot) {
            onSelectHotspot(item);
          }
        }}
        android_ripple={{ color: CoastalColors.primarySoft }}
        style={[
          styles.hotspotCard,
          platformCardShadow(3),
          isSelected && displayMode === 'split' && styles.hotspotCardSelected,
        ]}
        accessibilityRole="button"
        accessibilityLabel={`${item.name}, ${item.category}, ${item.distanceKm} km from Balasore`}
        testID={`hotspot_card_${item.id}`}
      >
        <View style={styles.cardImageWrap}>
          <Image source={{ uri: item.imageUrl }} style={styles.cardImage} resizeMode="cover" />
          <View style={[styles.categoryPillFloating, { backgroundColor: item.accentColor }]}>
            <Text style={styles.categoryPillText}>{item.category}</Text>
          </View>
          <Pressable
            onPress={() => toggleFavorite(item.id)}
            hitSlop={10}
            style={styles.favoriteIconBtn}
            accessibilityRole="button"
            accessibilityLabel={
              isFav ? `Remove ${item.name} from favorites` : `Save ${item.name} to favorites`
            }
          >
            <Ionicons
              name={isFav ? 'heart' : 'heart-outline'}
              size={18}
              color={isFav ? '#EF4444' : CoastalColors.white}
            />
          </Pressable>
        </View>

        <View style={styles.cardContent}>
          <View style={styles.cardMetaTop}>
            <Text style={styles.cardTitle} numberOfLines={1}>
              {item.name}
            </Text>
            <View style={styles.ratingBadge}>
              <Ionicons name="star" size={13} color={CoastalColors.amber} />
              <Text style={styles.ratingText}>{item.rating.toFixed(1)}</Text>
            </View>
          </View>

          <Text style={styles.odiaSubtitle} numberOfLines={1}>
            {item.odiaName} • {item.distanceKm} km {activeGps ? 'away' : 'from Balasore'} • {item.entryFee}
          </Text>

          {Boolean(item.eraOrFounded) && (
            <Text style={styles.eraSubtitle} numberOfLines={1}>
              {item.eraOrFounded}
            </Text>
          )}

          <Text style={styles.cardDesc} numberOfLines={2}>
            {item.historicalDescription || item.shortDescription}
          </Text>

          {Boolean(item.tags && item.tags.length > 0) && (
            <View style={styles.tagRow}>
              {(item.tags || []).slice(0, 3).map((tag) => (
                <View key={tag} style={styles.tagChip}>
                  <Text style={styles.tagChipText}>#{tag}</Text>
                </View>
              ))}
            </View>
          )}

          <View style={styles.cardActionsRow}>
            {displayMode !== 'list' && (
              <Pressable
                onPress={() => focusMarkerOnMap(item)}
                style={styles.secondaryActionBtn}
                accessibilityRole="button"
                accessibilityLabel={`Show ${item.name} on map`}
                testID={`focus_map_${item.id}`}
              >
                <Ionicons name="map-outline" size={14} color={CoastalColors.primaryDeep} />
                <Text style={styles.secondaryActionText}>Pin</Text>
              </Pressable>
            )}

            {onSelectHotspot && (
              <Pressable
                onPress={() => onSelectHotspot(item)}
                style={styles.secondaryActionBtn}
                accessibilityRole="button"
                accessibilityLabel={`View history and details for ${item.name}`}
                testID={`details_${item.id}`}
              >
                <Text style={styles.secondaryActionText}>History</Text>
              </Pressable>
            )}

            <Pressable
              onPress={() => openGoogleMapsDirections(item, activeGps)}
              style={[styles.directionsBtn, { flex: 1 }]}
              accessibilityRole="button"
              accessibilityLabel={`Get GPS directions to ${item.name}`}
              testID={`get_directions_${item.id}`}
            >
              <Ionicons name="navigate" size={15} color={CoastalColors.white} />
              <Text style={styles.directionsBtnText}>Get Directions</Text>
            </Pressable>
          </View>
        </View>
      </Pressable>
    );
  };

  if (displayMode === 'map') {
    return (
      <View style={styles.container}>
        {renderFilterControls()}
        <View style={styles.expandedMapContainer}>{renderGoogleMapSection(true)}</View>
      </View>
    );
  }

  return (
    <View style={styles.container}>
      <FlatList
        data={filteredHotspots}
        keyExtractor={(item) => item.id}
        renderItem={renderHotspotCard}
        contentContainerStyle={styles.listContent}
        refreshControl={
          onRefresh ? (
            <RefreshControl
              refreshing={refreshing}
              onRefresh={onRefresh}
              tintColor={CoastalColors.primary}
              colors={[CoastalColors.primary]}
            />
          ) : undefined
        }
        ListHeaderComponent={
          <View style={styles.listHeaderWrap}>
            {renderFilterControls()}
            {displayMode === 'split' && renderGoogleMapSection(false)}
          </View>
        }
        ListEmptyComponent={
          <View style={styles.emptyState}>
            <Ionicons name="compass-outline" size={36} color={CoastalColors.textMuted} />
            <Text style={styles.emptyTitle}>No Balasore hotspots found</Text>
            <Text style={styles.emptySubtitle}>
              Try clearing your search or selecting another category filter.
            </Text>
          </View>
        }
      />
    </View>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: CoastalColors.background,
  },
  listContent: {
    padding: Spacing.lg,
    paddingBottom: Spacing.xxl,
    gap: Spacing.md,
  },
  listHeaderWrap: {
    gap: Spacing.md,
    marginBottom: Spacing.xs,
  },
  controlsContainer: {
    paddingHorizontal: 0,
    gap: Spacing.sm,
  },
  headerRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: Spacing.sm,
    flexWrap: 'wrap',
  },
  headerTextWrap: {
    flex: 1,
    minWidth: 180,
  },
  headerTitle: {
    fontSize: 18,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  headerSubtitle: {
    fontSize: 12,
    color: CoastalColors.textSecondary,
    marginTop: 2,
  },
  modeSwitch: {
    flexDirection: 'row',
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.pill,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: 3,
    gap: 2,
  },
  modeBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 4,
    paddingHorizontal: 10,
    minHeight: 36,
    borderRadius: Radii.pill,
  },
  modeBtnActive: {
    backgroundColor: CoastalColors.primary,
  },
  modeBtnText: {
    fontSize: 12,
    fontWeight: '700',
    color: CoastalColors.textSecondary,
  },
  modeBtnTextActive: {
    color: CoastalColors.white,
  },
  searchBar: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.md,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    paddingHorizontal: Spacing.md,
    minHeight: 46,
  },
  searchInput: {
    flex: 1,
    fontSize: 14,
    color: CoastalColors.textPrimary,
  },
  chipsRow: {
    gap: Spacing.sm,
    paddingVertical: 2,
    paddingRight: Spacing.md,
  },
  chip: {
    paddingHorizontal: 14,
    minHeight: 38,
    justifyContent: 'center',
    borderRadius: Radii.pill,
    backgroundColor: CoastalColors.surface,
    borderWidth: 1,
    borderColor: CoastalColors.border,
  },
  chipActive: {
    backgroundColor: CoastalColors.primary,
    borderColor: CoastalColors.primary,
  },
  chipText: {
    fontSize: 12.5,
    fontWeight: '700',
    color: CoastalColors.textSecondary,
  },
  chipTextActive: {
    color: CoastalColors.white,
  },
  expandedMapContainer: {
    flex: 1,
    paddingHorizontal: Spacing.lg,
    paddingBottom: Spacing.lg,
    paddingTop: Spacing.sm,
  },
  mapCard: {
    borderRadius: Radii.lg,
    overflow: 'hidden',
    borderWidth: 1,
    borderColor: CoastalColors.border,
    backgroundColor: CoastalColors.surfaceSubtle,
    position: 'relative',
  },
  mapCardSplit: {
    height: 260,
  },
  mapCardExpanded: {
    flex: 1,
    minHeight: 420,
  },
  mapView: {
    ...StyleSheet.absoluteFillObject,
  },
  customMarkerPin: {
    width: 28,
    height: 28,
    borderRadius: 14,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 2,
    borderColor: CoastalColors.white,
  },
  customMarkerPinSelected: {
    width: 34,
    height: 34,
    borderRadius: 17,
    borderWidth: 2.5,
  },
  calloutBubble: {
    width: 210,
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.md,
    padding: 10,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    gap: 3,
  },
  calloutTitle: {
    fontSize: 13.5,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  calloutMeta: {
    fontSize: 11.5,
    color: CoastalColors.textSecondary,
  },
  calloutCtaRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    marginTop: 4,
  },
  calloutCtaText: {
    fontSize: 11.5,
    fontWeight: '800',
    color: CoastalColors.primary,
  },
  mapTopOverlay: {
    position: 'absolute',
    top: 10,
    left: 10,
    right: 10,
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  mapBadge: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    backgroundColor: 'rgba(255,255,255,0.94)',
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: Radii.pill,
    borderWidth: 1,
    borderColor: CoastalColors.border,
  },
  mapBadgeText: {
    fontSize: 11.5,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  mapControlsGroup: {
    flexDirection: 'row',
    gap: 6,
  },
  mapIconBtn: {
    width: 38,
    height: 38,
    borderRadius: 19,
    backgroundColor: 'rgba(255,255,255,0.95)',
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 1,
    borderColor: CoastalColors.border,
  },
  selectedMapOverlayCard: {
    position: 'absolute',
    left: 10,
    right: 10,
    bottom: 10,
    flexDirection: 'row',
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: Spacing.sm,
    gap: Spacing.sm,
    alignItems: 'center',
  },
  selectedMapThumb: {
    width: 82,
    height: 94,
    borderRadius: Radii.md,
    backgroundColor: CoastalColors.surfaceSubtle,
  },
  selectedMapBody: {
    flex: 1,
    gap: 3,
  },
  coordsLabel: {
    fontSize: 10.5,
    fontWeight: '600',
    color: CoastalColors.textMuted,
  },
  hotspotCard: {
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    overflow: 'hidden',
  },
  hotspotCardSelected: {
    borderColor: CoastalColors.primary,
    borderWidth: 1.5,
  },
  cardImageWrap: {
    height: 150,
    width: '100%',
    backgroundColor: CoastalColors.surfaceSubtle,
  },
  cardImage: {
    width: '100%',
    height: '100%',
  },
  categoryPillFloating: {
    position: 'absolute',
    left: 10,
    bottom: 10,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: Radii.pill,
  },
  categoryPill: {
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: Radii.pill,
  },
  categoryPillText: {
    fontSize: 10.5,
    fontWeight: '800',
    color: CoastalColors.white,
  },
  favoriteIconBtn: {
    position: 'absolute',
    right: 10,
    top: 10,
    width: 36,
    height: 36,
    borderRadius: 18,
    backgroundColor: 'rgba(7, 19, 27, 0.56)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  cardContent: {
    padding: Spacing.md,
    gap: 6,
  },
  cardMetaTop: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: Spacing.sm,
  },
  cardTitle: {
    flex: 1,
    fontSize: 15.5,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  ratingBadge: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 3,
    backgroundColor: CoastalColors.amberSoft,
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: Radii.pill,
  },
  ratingText: {
    fontSize: 12,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  odiaSubtitle: {
    fontSize: 12,
    fontWeight: '600',
    color: CoastalColors.primaryDeep,
  },
  eraSubtitle: {
    fontSize: 11.5,
    fontWeight: '700',
    color: CoastalColors.amber,
  },
  cardDesc: {
    fontSize: 12.5,
    lineHeight: 18,
    color: CoastalColors.textSecondary,
  },
  tagRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: 6,
    marginTop: 2,
  },
  tagChip: {
    backgroundColor: CoastalColors.surfaceSubtle,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    borderRadius: Radii.pill,
    paddingHorizontal: 8,
    paddingVertical: 2,
  },
  tagChipText: {
    fontSize: 10.5,
    fontWeight: '600',
    color: CoastalColors.textMuted,
  },
  cardActionsRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: Spacing.sm,
    marginTop: 6,
  },
  secondaryActionBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 4,
    paddingHorizontal: 12,
    minHeight: 42,
    borderRadius: Radii.sm,
    backgroundColor: CoastalColors.primarySoft,
  },
  secondaryActionText: {
    fontSize: 12.5,
    fontWeight: '700',
    color: CoastalColors.primaryDeep,
  },
  directionsBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    paddingHorizontal: 14,
    minHeight: 42,
    borderRadius: Radii.sm,
    backgroundColor: CoastalColors.primary,
  },
  directionsBtnText: {
    fontSize: 13,
    fontWeight: '800',
    color: CoastalColors.white,
  },
  emptyState: {
    paddingVertical: 48,
    alignItems: 'center',
    gap: 6,
  },
  emptyTitle: {
    fontSize: 15.5,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  emptySubtitle: {
    fontSize: 13,
    color: CoastalColors.textSecondary,
    textAlign: 'center',
  },
});
