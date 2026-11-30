import React from 'react';
import { Pressable, ScrollView, Share, StyleSheet, Text, View } from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { NativeStackScreenProps } from '@react-navigation/native-stack';
import { NewsStackParamList } from '../navigation/RootNavigator';
import { CoastalColors, platformCardShadow, Radii, Spacing } from '../theme/theme';

type Props = NativeStackScreenProps<NewsStackParamList, 'NewsDetail'>;

export function NewsDetailScreen({ route }: Props) {
  const { article } = route.params;

  const handleShare = async () => {
    await Share.share({
      title: article.title,
      message: `${article.title}\n\n${article.summary}\n— via Baleshwar 360 (${article.source})`,
    });
  };

  return (
    <ScrollView
      style={styles.container}
      contentContainerStyle={styles.content}
      showsVerticalScrollIndicator={false}
    >
      <View style={[styles.articleCard, platformCardShadow(3)]}>
        <View style={styles.metaRow}>
          <View style={styles.pill}>
            <Text style={styles.pillText}>{article.category}</Text>
          </View>
          <Text style={styles.timeText}>{article.publishedAt}</Text>
        </View>

        <Text style={styles.title}>{article.title}</Text>
        <Text style={styles.source}>Reported by {article.source} • Baleshwar District</Text>

        <View style={styles.divider} />

        <Text style={styles.body}>{article.summary}</Text>

        <Pressable
          onPress={handleShare}
          android_ripple={{ color: 'rgba(255,255,255,0.25)' }}
          style={({ pressed }) => [styles.shareBtn, pressed && { opacity: 0.88 }]}
        >
          <Ionicons name="share-social-outline" size={18} color={CoastalColors.white} />
          <Text style={styles.shareText}>Share Baleshwar Update</Text>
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
  },
  articleCard: {
    backgroundColor: CoastalColors.surface,
    borderRadius: Radii.lg,
    borderWidth: 1,
    borderColor: CoastalColors.border,
    padding: Spacing.xl,
    gap: Spacing.md,
  },
  metaRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
  },
  pill: {
    backgroundColor: CoastalColors.primarySoft,
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: Radii.pill,
  },
  pillText: {
    fontSize: 11.5,
    fontWeight: '700',
    color: CoastalColors.primaryDeep,
  },
  timeText: {
    fontSize: 12,
    color: CoastalColors.textMuted,
  },
  title: {
    fontSize: 21,
    fontWeight: '800',
    lineHeight: 28,
    color: CoastalColors.textPrimary,
  },
  source: {
    fontSize: 13,
    fontWeight: '600',
    color: CoastalColors.primary,
  },
  divider: {
    height: StyleSheet.hairlineWidth,
    backgroundColor: CoastalColors.border,
  },
  body: {
    fontSize: 15.5,
    lineHeight: 24,
    color: CoastalColors.textSecondary,
  },
  shareBtn: {
    marginTop: Spacing.sm,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    backgroundColor: CoastalColors.primary,
    borderRadius: Radii.md,
    minHeight: 48,
  },
  shareText: {
    color: CoastalColors.white,
    fontWeight: '700',
    fontSize: 14.5,
  },
});
