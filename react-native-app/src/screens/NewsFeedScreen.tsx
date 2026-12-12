import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  FlatList,
  Pressable,
  RefreshControl,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { NativeStackScreenProps } from '@react-navigation/native-stack';
import { NewsStackParamList } from '../navigation/RootNavigator';
import { FALLBACK_NEWS, fetchBalasoreNews } from '../services/balasoreApi';
import { CoastalColors, platformCardShadow, Radii, Spacing } from '../theme/theme';
import { NewsArticle, NewsCategory } from '../types/balasore';

type Props = NativeStackScreenProps<NewsStackParamList, 'NewsFeedHome'>;

const NEWS_CATEGORIES: NewsCategory[] = [
  'All',
  'Local News',
  'Politics',
  'Events',
  'Community Updates',
  'Weather',
  'Sports',
  'Tourism',
];

export function NewsFeedScreen({ navigation }: Props) {
  const [articles, setArticles] = useState<NewsArticle[]>(FALLBACK_NEWS);
  const [selectedCategory, setSelectedCategory] = useState<NewsCategory>('All');
  const [query, setQuery] = useState('');
  const [bookmarkedIds, setBookmarkedIds] = useState<Record<string, boolean>>({});
  const [refreshing, setRefreshing] = useState(false);
  const [isLive, setIsLive] = useState(false);

  const loadNews = useCallback(async () => {
    setRefreshing(true);
    const result = await fetchBalasoreNews();
    setArticles(result.articles);
    setIsLive(result.isLive);
    setRefreshing(false);
  }, []);

  useEffect(() => {
    loadNews();
  }, [loadNews]);

  const filteredArticles = useMemo(() => {
    const q = query.trim().toLowerCase();
    return articles.filter((item) => {
      const catMatch = selectedCategory === 'All' || item.category === selectedCategory;
      const queryMatch =
        !q ||
        item.title.toLowerCase().includes(q) ||
        item.summary.toLowerCase().includes(q) ||
        item.source.toLowerCase().includes(q);
      return catMatch && queryMatch;
    });
  }, [articles, selectedCategory, query]);

  const toggleBookmark = (id: string) => {
    setBookmarkedIds((prev) => ({ ...prev, [id]: !prev[id] }));
  };

  return (
    <View style={styles.container}>
      <FlatList
        data={filteredArticles}
        keyExtractor={(item) => item.id}
        contentContainerStyle={styles.listContent}
        refreshControl={
          <RefreshControl
            refreshing={refreshing}
            onRefresh={loadNews}
            tintColor={CoastalColors.primary}
            colors={[CoastalColors.primary]}
          />
        }
        ListHeaderComponent={
          <View style={styles.headerBlock}>
            {/* Status Pill */}
            <View style={styles.statusRow}>
              <View style={styles.liveBadge}>
                <View
                  style={[
                    styles.liveDot,
                    { backgroundColor: isLive ? CoastalColors.emerald : CoastalColors.amber },
                  ]}
                />
                <Text style={styles.liveText}>
                  {isLive ? 'LIVE BALESHWAR DESK' : 'CACHED DISTRICT BRIEF'}
                </Text>
              </View>
              <Text style={styles.countText}>{filteredArticles.length} stories</Text>
            </View>

            {/* Cross-platform Search Bar */}
            <View style={styles.searchBar}>
              <Ionicons name="search" size={18} color={CoastalColors.textMuted} />
              <TextInput
                value={query}
                onChangeText={setQuery}
                placeholder="Search Baleshwar news, Chandipur, transit..."
                placeholderTextColor={CoastalColors.textMuted}
                style={styles.searchInput}
                returnKeyType="search"
                clearButtonMode="while-editing"
              />
            </View>

            {/* Category Filter Chips */}
            <ScrollView
              horizontal
              showsHorizontalScrollIndicator={false}
              contentContainerStyle={styles.chipRow}
            >
              {NEWS_CATEGORIES.map((category) => {
                const active = selectedCategory === category;
                return (
                  <Pressable
                    key={category}
                    onPress={() => setSelectedCategory(category)}
                    android_ripple={{ color: CoastalColors.primarySoft }}
                    style={({ pressed }) => [
                      styles.chip,
                      active && styles.chipActive,
                      pressed && styles.pressed,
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
        ListEmptyComponent={
          <View style={styles.emptyBox}>
            <Ionicons name="newspaper-outline" size={36} color={CoastalColors.textMuted} />
            <Text style={styles.emptyTitle}>No matching Baleshwar stories</Text>
            <Text style={styles.emptySub}>Try clearing your search or choosing another category.</Text>
          </View>
        }
        renderItem={({ item }) => {
          const saved = Boolean(bookmarkedIds[item.id]);
          return (
            <Pressable
              onPress={() => navigation.navigate('NewsDetail', { article: item })}
              android_ripple={{ color: CoastalColors.primarySoft }}
              style={({ pressed }) => [
                styles.card,
                platformCardShadow(3),
                pressed && styles.pressed,
              ]}
            >
              <View style={styles.cardTopRow}>
                <View style={styles.badgeGroup}>
                  {item.isBreaking && (
                    <View style={styles.breakingPill}>
                      <Text style={styles.breakingText}>BREAKING</Text>
                    </View>
                  )}
                  <View style={styles.categoryPill}>
                    <Text style={styles.categoryText}>{item.category}</Text>
                  </View>
                </View>

                <Pressable
                  onPress={() => toggleBookmark(item.id)}
                  hitSlop={12}
                  accessibilityRole="button"
                  accessibilityLabel={saved ? 'Remove bookmark' : 'Bookmark article'}
                >
                  <Ionicons
                    name={saved ? 'bookmark' : 'bookmark-outline'}
                    size={20}
                    color={saved ? CoastalColors.primary : CoastalColors.textMuted}
                  />
                </Pressable>
              </View>

              <Text style={styles.cardTitle}>{item.title}</Text>
              <Text style={styles.cardSummary} numberOfLines={3}>
                {item.summary}
              </Text>

              <View style={styles.cardFooter}>
                <Text style={styles.sourceText}>{item.source}</Text>
                <Text style={styles.timeText}>{item.publishedAt}</Text>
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
  headerBlock: {
    gap: Spacing.md,
    marginBottom: Spacing.xs,
  },
  statusRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  liveBadge: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    backgroundColor: CoastalColors.surface,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: Radii.pill,
    borderWidth: 1,
    borderColor: CoastalColors.border,
  },
  liveDot: {
    width: 7,
    height: 7,
    borderRadius: 4,
  },
  liveText: {
    fontSize: 10.5,
    fontWeight: '800',
    letterSpacing: 0.6,
    color: CoastalColors.textPrimary,
  },
  countText: {
    fontSize: 12,
    fontWeight: '600',
    color: CoastalColors.textMuted,
  },
  searchBar: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: Spacing.sm,
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.md,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    paddingHorizontal: Spacing.md,
    minHeight: 46,
  },
  searchInput: {
    flex: 1,
    fontSize: 14.5,
    color: CoastalColors.textPrimary,
    paddingVertical: 10,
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
  card: {
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: Spacing.lg,
    gap: Spacing.sm,
  },
  cardTopRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  badgeGroup: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  breakingPill: {
    backgroundColor: CoastalColors.dangerSoft,
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: Radii.pill,
  },
  breakingText: {
    fontSize: 10,
    fontWeight: '800',
    color: CoastalColors.danger,
    letterSpacing: 0.5,
  },
  categoryPill: {
    backgroundColor: CoastalColors.primarySoft,
    paddingHorizontal: 9,
    paddingVertical: 3,
    borderRadius: Radii.pill,
  },
  categoryText: {
    fontSize: 11,
    fontWeight: '700',
    color: CoastalColors.primaryDeep,
  },
  cardTitle: {
    fontSize: 16.5,
    fontWeight: '700',
    lineHeight: 22,
    color: CoastalColors.textPrimary,
  },
  cardSummary: {
    fontSize: 14,
    lineHeight: 20,
    color: CoastalColors.textSecondary,
  },
  cardFooter: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginTop: 4,
    paddingTop: 8,
    borderTopWidth: StyleSheet.hairlineWidth,
    borderTopColor: CoastalColors.border,
  },
  sourceText: {
    fontSize: 12,
    fontWeight: '700',
    color: CoastalColors.primary,
  },
  timeText: {
    fontSize: 12,
    color: CoastalColors.textMuted,
  },
  emptyBox: {
    alignItems: 'center',
    paddingVertical: 48,
    gap: 6,
  },
  emptyTitle: {
    fontSize: 16,
    fontWeight: '700',
    color: CoastalColors.textPrimary,
  },
  emptySub: {
    fontSize: 13.5,
    color: CoastalColors.textMuted,
  },
  pressed: {
    opacity: 0.85,
  },
});
