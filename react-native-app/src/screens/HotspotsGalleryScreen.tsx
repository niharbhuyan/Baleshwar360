import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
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
  useWindowDimensions,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { NativeStackScreenProps } from '@react-navigation/native-stack';
import { HotspotsStackParamList } from '../navigation/RootNavigator';
import { FALLBACK_HOTSPOTS, fetchBalasoreHotspots } from '../services/balasoreApi';
import { CoastalColors, platformCardShadow, Radii, Spacing } from '../theme/theme';
import { HotspotCategory, TouristHotspot } from '../types/balasore';

type Props = NativeStackScreenProps<HotspotsStackParamList, 'HotspotsGalleryHome'>;
type ViewMode = 'gallery' | 'map';

const HOTSPOT_CATEGORIES: HotspotCategory[] = [
  'All',
  'Beach',
  'Temple',
  'Picnic',
  'Festival',
  'Wildlife',
  'Heritage',
];

// Geographic bounding box covering Balasore district (Kuldiha -> Talasari, Soro -> Raibania)
const MAP_BOUNDS = {
  minLat: 21.25,
  maxLat: 21.95,
  minLon: 86.58,
  maxLon: 87.55,
};

function projectToMapPercent(lat: number, lon: number) {
  const xNorm = (lon - MAP_BOUNDS.minLon) / (MAP_BOUNDS.maxLon - MAP_BOUNDS.minLon);
  const yNorm = 1 - (lat - MAP_BOUNDS.minLat) / (MAP_BOUNDS.maxLat - MAP_BOUNDS.minLat);
  return {
    leftPct: Math.max(8, Math.min(92, xNorm * 100)),
    topPct: Math.max(10, Math.min(88, yNorm * 100)),
  };
}

export function HotspotsGalleryScreen({ navigation }: Props) {
  const { width } = useWindowDimensions();
  const numColumns = width >= 760 ? 3 : 2;
  const horizontalPadding = Spacing.lg * 2;
  const totalGap = Spacing.md * (numColumns - 1);
  const cardWidth = Math.floor((width - horizontalPadding - totalGap) / numColumns);

  const [hotspots, setHotspots] = useState<TouristHotspot[]>(FALLBACK_HOTSPOTS);
  const [selectedCategory, setSelectedCategory] = useState<HotspotCategory>('All');
  const [searchQuery, setSearchQuery] = useState('');
  const [viewMode, setViewMode] = useState<ViewMode>('gallery');
  const [selectedMapSpotId, setSelectedMapSpotId] = useState<string>(FALLBACK_HOTSPOTS[0].id);
  const [favorites, setFavorites] = useState<Record<string, boolean>>({});
  const [refreshing, setRefreshing] = useState(false);

  const loadHotspots = useCallback(async () => {
    setRefreshing(true);
    const { hotspots: list } = await fetchBalasoreHotspots();
    setHotspots(list);
    setRefreshing(false);
  }, []);

  useEffect(() => {
    loadHotspots();
  }, [loadHotspots]);

  const filteredHotspots = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return hotspots.filter((spot) => {
      const catMatch = selectedCategory === 'All' || spot.category === selectedCategory;
      const queryMatch =
        !q ||
        spot.name.toLowerCase().includes(q) ||
        spot.odiaName.toLowerCase().includes(q) ||
        spot.shortDescription.toLowerCase().includes(q) ||
        spot.category.toLowerCase().includes(q);
      return catMatch && queryMatch;
    });
  }, [hotspots, selectedCategory, searchQuery]);

  const selectedMapSpot = useMemo(() => {
    return (
      filteredHotspots.find((s) => s.id === selectedMapSpotId) ||
      filteredHotspots[0] ||
      hotspots[0]
    );
  }, [filteredHotspots, selectedMapSpotId, hotspots]);

  const toggleFavorite = (id: string) => {
    setFavorites((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  const openExternalDirections = (spot: TouristHotspot) => {
    const label = encodeURIComponent(spot.name);
    const nativeUrl =
      Platform.OS === 'ios'
        ? `maps://?ll=${spot.latitude},${spot.longitude}&q=${label}`
        : `geo:${spot.latitude},${spot.longitude}?q=${spot.latitude},${spot.longitude}(${label})`;
    Linking.openURL(nativeUrl).catch(() => {
      Linking.openURL(
        `https://www.google.com/maps/search/?api=1&query=${spot.latitude},${spot.longitude}`
      );
    });
  };

  const renderFilterHeader = () => (
    <View style={styles.headerBlock}>
      <View style={styles.topControlRow}>
        <View style={{ flex: 1 }}>
          <Text style={styles.subtitle}>
            Explore Balasore beaches, sacred temples, wildlife & heritage spots
          </Text>
        </View>
        <View style={styles.modeToggleWrap}>
          <Pressable
            onPress={() => setViewMode('gallery')}
            style={[styles.modeBtn, viewMode === 'gallery' && styles.modeBtnActive]}
            accessibilityRole="button"
            accessibilityLabel="Switch to Gallery View"
          >
            <Ionicons
              name="grid"
              size={14}
              color={viewMode === 'gallery' ? CoastalColors.white : CoastalColors.textSecondary}
            />
            <Text style={[styles.modeBtnText, viewMode === 'gallery' && styles.modeBtnTextActive]}>
              List
            </Text>
          </Pressable>
          <Pressable
            onPress={() => setViewMode('map')}
            style={[styles.modeBtn, viewMode === 'map' && styles.modeBtnActive]}
            accessibilityRole="button"
            accessibilityLabel="Switch to Map View"
          >
            <Ionicons
              name="map"
              size={14}
              color={viewMode === 'map' ? CoastalColors.white : CoastalColors.textSecondary}
            />
            <Text style={[styles.modeBtnText, viewMode === 'map' && styles.modeBtnTextActive]}>
              Map
            </Text>
          </Pressable>
        </View>
      </View>

      <View style={styles.searchBar}>
        <Ionicons name="search" size={17} color={CoastalColors.textMuted} />
        <TextInput
          value={searchQuery}
          onChangeText={setSearchQuery}
          placeholder="Search Chandipur, Remuna, Kuldiha..."
          placeholderTextColor={CoastalColors.textMuted}
          style={styles.searchInput}
          returnKeyType="search"
          clearButtonMode="while-editing"
        />
        {searchQuery.length > 0 && (
          <Pressable onPress={() => setSearchQuery('')} hitSlop={8}>
            <Ionicons name="close-circle" size={17} color={CoastalColors.textMuted} />
          </Pressable>
        )}
      </View>

      <ScrollView
        horizontal
        showsHorizontalScrollIndicator={false}
        contentContainerStyle={styles.chipRow}
      >
        {HOTSPOT_CATEGORIES.map((category) => {
          const active = selectedCategory === category;
          return (
            <Pressable
              key={category}
              onPress={() => setSelectedCategory(category)}
              android_ripple={{ color: CoastalColors.primarySoft }}
              style={({ pressed }) => [
                styles.chip,
                active && styles.chipActive,
                pressed && { opacity: 0.85 },
              ]}
            >
              <Text style={[styles.chipText, active && styles.chipTextActive]}>{category}</Text>
            </Pressable>
          );
        })}
      </ScrollView>
    </View>
  );

  if (viewMode === 'map') {
    return (
      <ScrollView
        style={styles.container}
        contentContainerStyle={styles.mapContainerContent}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={loadHotspots}
            tintColor={CoastalColors.primary}
            colors={[CoastalColors.primary]}
          />
        }
      >
        {renderFilterHeader()}

        {/* Interactive District Map Canvas */}
        <View style={[styles.mapCanvas, platformCardShadow(4)]}>
          {/* Decorative Coastal Bay of Bengal Ribbon on East */}
          <View style={styles.bayOfBengalBand}>
            <Text style={styles.bayLabel}>BAY OF BENGAL</Text>
          </View>
          {/* Decorative Nilagiri Foothill Green Belt on West */}
          <View style={styles.nilagiriHillBelt} />

          {/* Grid Coordinate Header */}
          <View style={styles.mapTopBadge}>
            <Ionicons name="compass" size={13} color={CoastalColors.primaryDeep} />
            <Text style={styles.mapTopBadgeText}>
              Balasore District Map • {filteredHotspots.length} pins
            </Text>
          </View>

          {/* Plotting Tourist Attraction Pins */}
          {filteredHotspots.slice(0, 18).map((spot) => {
            const { leftPct, topPct } = projectToMapPercent(spot.latitude, spot.longitude);
            const isSelected = selectedMapSpot?.id === spot.id;
            return (
              <Pressable
                key={spot.id}
                onPress={() => setSelectedMapSpotId(spot.id)}
                hitSlop={8}
                style={[
                  styles.mapPinWrap,
                  { left: `${leftPct}%`, top: `${topPct}%` },
                  isSelected && styles.mapPinWrapSelected,
                ]}
                accessibilityRole="button"
                accessibilityLabel={`Select ${spot.name} on map`}
              >
                <View
                  style={[
                    styles.mapPinDot,
                    { backgroundColor: spot.accentColor },
                    isSelected && styles.mapPinDotSelected,
                  ]}
                >
                  <Ionicons name="location" size={isSelected ? 15 : 12} color={CoastalColors.white} />
                </View>
                {isSelected && (
                  <View style={styles.mapPinLabelPill}>
                    <Text style={styles.mapPinLabelText} numberOfLines={1}>
                      {spot.name}
                    </Text>
                  </View>
                )}
              </Pressable>
            );
          })}
        </View>

        {/* Active Map Pin Preview Card */}
        {selectedMapSpot && (
          <View style={[styles.mapDetailCard, platformCardShadow(4)]}>
            <Image
              source={{ uri: selectedMapSpot.imageUrl }}
              style={styles.mapDetailThumb}
              resizeMode="cover"
            />
            <View style={{ flex: 1, gap: 4 }}>
              <View style={styles.mapDetailTopRow}>
                <View style={[styles.inlineBadge, { backgroundColor: selectedMapSpot.accentColor }]}>
                  <Text style={styles.inlineBadgeText}>{selectedMapSpot.category}</Text>
                </View>
                <Text style={styles.coordsText}>
                  {selectedMapSpot.latitude.toFixed(4)}°N, {selectedMapSpot.longitude.toFixed(4)}°E
                </Text>
              </View>
              <Text style={styles.mapDetailTitle} numberOfLines={1}>
                {selectedMapSpot.name}
              </Text>
              <Text style={styles.spotDesc} numberOfLines={2}>
                {selectedMapSpot.shortDescription}
              </Text>
              <View style={styles.mapActionRow}>
                <Pressable
                  onPress={() => navigation.navigate('HotspotDetail', { hotspot: selectedMapSpot })}
                  style={styles.secondaryBtn}
                >
                  <Text style={styles.secondaryBtnText}>Details</Text>
                </Pressable>
                <Pressable
                  onPress={() => openExternalDirections(selectedMapSpot)}
                  style={styles.primaryMapBtn}
                >
                  <Ionicons name="navigate" size={14} color={CoastalColors.white} />
                  <Text style={styles.primaryMapBtnText}>Navigate</Text>
                </Pressable>
              </View>
            </View>
          </View>
        )}
      </ScrollView>
    );
  }

  return (
    <View style={styles.container}>
      <FlatList
        key={`gallery-cols-${numColumns}`}
        data={filteredHotspots}
        numColumns={numColumns}
        keyExtractor={(item) => item.id}
        contentContainerStyle={styles.listContent}
        columnWrapperStyle={styles.columnRow}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={loadHotspots}
            tintColor={CoastalColors.primary}
            colors={[CoastalColors.primary]}
          />
        }
        ListHeaderComponent={renderFilterHeader()}
        ListEmptyComponent={
          <View style={styles.emptyBox}>
            <Ionicons name="compass-outline" size={34} color={CoastalColors.textMuted} />
            <Text style={styles.emptyTitle}>No landmarks match your filter</Text>
            <Text style={styles.emptySub}>Try clearing the search bar or switching categories.</Text>
          </View>
        }
        renderItem={({ item }) => {
          const isFav = Boolean(favorites[item.id]);
          return (
            <Pressable
              onPress={() => navigation.navigate('HotspotDetail', { hotspot: item })}
              android_ripple={{ color: CoastalColors.primarySoft }}
              style={({ pressed }) => [
                styles.galleryCard,
                platformCardShadow(3),
                { width: cardWidth },
                pressed && { opacity: 0.9 },
              ]}
            >
              <View style={styles.imageWrap}>
                <Image source={{ uri: item.imageUrl }} style={styles.cardImage} resizeMode="cover" />
                <View style={[styles.categoryTag, { backgroundColor: item.accentColor }]}>
                  <Text style={styles.categoryTagText}>{item.category}</Text>
                </View>
                <Pressable
                  onPress={() => toggleFavorite(item.id)}
                  hitSlop={10}
                  style={styles.favBtn}
                  accessibilityRole="button"
                  accessibilityLabel={isFav ? 'Remove favorite' : 'Add favorite'}
                >
                  <Ionicons
                    name={isFav ? 'heart' : 'heart-outline'}
                    size={17}
                    color={isFav ? '#EF4444' : CoastalColors.white}
                  />
                </Pressable>
              </View>

              <View style={styles.cardBody}>
                <Text style={styles.spotName} numberOfLines={1}>
                  {item.name}
                </Text>
                <Text style={styles.spotDesc} numberOfLines={2}>
                  {item.shortDescription}
                </Text>
                <View style={styles.spotMetaRow}>
                  <View style={styles.ratingRow}>
                    <Ionicons name="star" size={13} color={CoastalColors.amber} />
                    <Text style={styles.ratingText}>{item.rating.toFixed(1)}</Text>
                  </View>
                  <Text style={styles.distanceText}>{item.distanceKm} km</Text>
                </View>
              </View>
            </Pressable>
          );
        }}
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
  mapContainerContent: {
    padding: Spacing.lg,
    paddingBottom: Spacing.xxl,
    gap: Spacing.md,
  },
  columnRow: {
    gap: Spacing.md,
  },
  headerBlock: {
    gap: Spacing.md,
    marginBottom: Spacing.xs,
  },
  topControlRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: Spacing.sm,
  },
  subtitle: {
    fontSize: 13,
    color: CoastalColors.textSecondary,
    lineHeight: 18,
  },
  modeToggleWrap: {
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
    gap: 4,
    paddingHorizontal: 10,
    paddingVertical: 6,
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
    height: 44,
  },
  searchInput: {
    flex: 1,
    fontSize: 13.5,
    color: CoastalColors.textPrimary,
  },
  chipRow: {
    gap: Spacing.sm,
    paddingRight: Spacing.md,
  },
  chip: {
    paddingHorizontal: 14,
    paddingVertical: 8,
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
  mapCanvas: {
    height: 310,
    borderRadius: Radii.lg,
    backgroundColor: '#EBF5EC',
    borderWidth: 1,
    borderColor: CoastalColors.border,
    overflow: 'hidden',
    position: 'relative',
  },
  bayOfBengalBand: {
    position: 'absolute',
    right: 0,
    top: 0,
    bottom: 0,
    width: '28%',
    backgroundColor: '#CBE9F5',
    borderLeftWidth: 2,
    borderLeftColor: '#90D2EB',
    justifyContent: 'flex-end',
    alignItems: 'center',
    paddingBottom: 14,
  },
  bayLabel: {
    fontSize: 9.5,
    fontWeight: '800',
    letterSpacing: 1.4,
    color: CoastalColors.primaryDeep,
  },
  nilagiriHillBelt: {
    position: 'absolute',
    left: 0,
    top: '25%',
    bottom: 0,
    width: '32%',
    backgroundColor: '#DCEFD9',
    borderTopRightRadius: 80,
  },
  mapTopBadge: {
    position: 'absolute',
    top: 10,
    left: 10,
    zIndex: 4,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    backgroundColor: 'rgba(255,255,255,0.92)',
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: Radii.pill,
    borderWidth: 1,
    borderColor: CoastalColors.border,
  },
  mapTopBadgeText: {
    fontSize: 11,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  mapPinWrap: {
    position: 'absolute',
    marginLeft: -13,
    marginTop: -13,
    alignItems: 'center',
    zIndex: 5,
  },
  mapPinWrapSelected: {
    zIndex: 20,
  },
  mapPinDot: {
    width: 26,
    height: 26,
    borderRadius: 13,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 2,
    borderColor: CoastalColors.white,
  },
  mapPinDotSelected: {
    width: 32,
    height: 32,
    borderRadius: 16,
    transform: [{ scale: 1.1 }],
  },
  mapPinLabelPill: {
    marginTop: 2,
    maxWidth: 130,
    backgroundColor: CoastalColors.textPrimary,
    paddingHorizontal: 7,
    paddingVertical: 2,
    borderRadius: 8,
  },
  mapPinLabelText: {
    color: CoastalColors.white,
    fontSize: 10,
    fontWeight: '700',
  },
  mapDetailCard: {
    flexDirection: 'row',
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: Spacing.md,
    gap: Spacing.md,
    alignItems: 'center',
  },
  mapDetailThumb: {
    width: 88,
    height: 98,
    borderRadius: Radii.md,
    backgroundColor: CoastalColors.surfaceSubtle,
  },
  mapDetailTopRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 6,
  },
  inlineBadge: {
    paddingHorizontal: 7,
    paddingVertical: 2,
    borderRadius: Radii.pill,
  },
  inlineBadgeText: {
    color: CoastalColors.white,
    fontSize: 10,
    fontWeight: '800',
  },
  coordsText: {
    fontSize: 10.5,
    fontWeight: '600',
    color: CoastalColors.textMuted,
  },
  mapDetailTitle: {
    fontSize: 15,
    fontWeight: '800',
    color: CoastalColors.textPrimary,
  },
  mapActionRow: {
    flexDirection: 'row',
    gap: Spacing.sm,
    marginTop: 4,
  },
  secondaryBtn: {
    paddingHorizontal: 12,
    paddingVertical: 7,
    borderRadius: Radii.sm,
    backgroundColor: CoastalColors.primarySoft,
  },
  secondaryBtnText: {
    fontSize: 12,
    fontWeight: '700',
    color: CoastalColors.primaryDeep,
  },
  primaryMapBtn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    paddingHorizontal: 12,
    paddingVertical: 7,
    borderRadius: Radii.sm,
    backgroundColor: CoastalColors.primary,
  },
  primaryMapBtnText: {
    fontSize: 12,
    fontWeight: '700',
    color: CoastalColors.white,
  },
  galleryCard: {
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    overflow: 'hidden',
  },
  imageWrap: {
    height: 132,
    width: '100%',
    backgroundColor: CoastalColors.surfaceSubtle,
  },
  cardImage: {
    width: '100%',
    height: '100%',
  },
  categoryTag: {
    position: 'absolute',
    left: 8,
    bottom: 8,
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: Radii.pill,
  },
  categoryTagText: {
    fontSize: 10,
    fontWeight: '800',
    color: CoastalColors.white,
  },
  favBtn: {
    position: 'absolute',
    right: 8,
    top: 8,
    width: 30,
    height: 30,
    borderRadius: 15,
    backgroundColor: 'rgba(7, 19, 27, 0.52)',
    alignItems: 'center',
    justifyContent: 'center',
  },
  cardBody: {
    padding: Spacing.md,
    gap: 5,
  },
  spotName: {
    fontSize: 14.5,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  spotDesc: {
    fontSize: 12,
    lineHeight: 16.5,
    color: CoastalColors.textSecondary,
  },
  spotMetaRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginTop: 4,
  },
  ratingRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 3,
  },
  ratingText: {
    fontSize: 12,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  distanceText: {
    fontSize: 11.5,
    fontWeight: '700',
    color: CoastalColors.primary,
  },
  emptyBox: {
    paddingVertical: 48,
    alignItems: 'center',
    gap: 6,
  },
  emptyTitle: {
    fontSize: 15,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  emptySub: {
    fontSize: 12.5,
    color: CoastalColors.textSecondary,
  },
});
