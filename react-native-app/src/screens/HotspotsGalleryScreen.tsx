import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  FlatList,
  Image,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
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

const HOTSPOT_CATEGORIES: HotspotCategory[] = [
  'All',
  'Beach',
  'Temple',
  'Picnic',
  'Festival',
  'Wildlife',
  'Heritage',
];

export function HotspotsGalleryScreen({ navigation }: Props) {
  const { width } = useWindowDimensions();
  const numColumns = width >= 760 ? 3 : 2;
  const horizontalPadding = Spacing.lg * 2;
  const totalGap = Spacing.md * (numColumns - 1);
  const cardWidth = Math.floor((width - horizontalPadding - totalGap) / numColumns);

  const [hotspots, setHotspots] = useState<TouristHotspot[]>(FALLBACK_HOTSPOTS);
  const [selectedCategory, setSelectedCategory] = useState<HotspotCategory>('All');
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
    if (selectedCategory === 'All') return hotspots;
    return hotspots.filter((spot) => spot.category === selectedCategory);
  }, [hotspots, selectedCategory]);

  const toggleFavorite = (id: string) => {
    setFavorites((prev) => ({ ...prev, [id]: !prev[id] }));
  };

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
        ListHeaderComponent={
          <View style={styles.headerBlock}>
            <Text style={styles.subtitle}>
              Discover Baleshwar’s beaches, sacred temples, picnic valleys, wildlife & vibrant festivals
            </Text>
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
                    <Text style={[styles.chipText, active && styles.chipTextActive]}>
                      {category}
                    </Text>
                  </Pressable>
                );
              })}
            </ScrollView>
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
  columnRow: {
    gap: Spacing.md,
  },
  headerBlock: {
    gap: Spacing.md,
    marginBottom: Spacing.xs,
  },
  subtitle: {
    fontSize: 13.5,
    color: CoastalColors.textSecondary,
    lineHeight: 19,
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
});
