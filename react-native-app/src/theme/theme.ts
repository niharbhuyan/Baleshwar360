import { Platform, ViewStyle } from 'react-native';

export const CoastalColors = {
  // Bay of Bengal Coastal Editorial Light Palette
  primary: '#006B8F',
  primaryDeep: '#004B66',
  primarySoft: '#E3F4F8',
  secondary: '#D95D39',
  secondarySoft: '#FDF2EC',
  emerald: '#0E8A6D',
  emeraldSoft: '#E3F7F1',
  amber: '#C77716',
  amberSoft: '#FEF5E7',
  danger: '#C62828',
  dangerSoft: '#FDECEC',

  background: '#F5F8FA',
  surface: '#FFFFFF',
  surfaceSubtle: '#EFF4F7',
  border: '#DCE6EC',
  textPrimary: '#0D1B24',
  textSecondary: '#4F6475',
  textMuted: '#7B8F9E',
  white: '#FFFFFF',
  overlayDark: 'rgba(4, 20, 31, 0.78)',
} as const;

export const Spacing = {
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 20,
  xxl: 24,
} as const;

export const Radii = {
  sm: 10,
  md: 16,
  lg: 22,
  pill: 999,
} as const;

/**
 * Cross-platform elevation helper producing soft iOS shadows and crisp Android Material elevation.
 */
export function platformCardShadow(elevation = 3): ViewStyle {
  return Platform.select<ViewStyle>({
    ios: {
      shadowColor: '#07131B',
      shadowOffset: { width: 0, height: Math.max(2, elevation) },
      shadowOpacity: 0.08,
      shadowRadius: elevation * 3,
    },
    android: {
      elevation,
    },
    default: {},
  }) as ViewStyle;
}
