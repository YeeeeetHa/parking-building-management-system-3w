import { Platform, type ViewStyle } from 'react-native';

export type ThemePreference = 'light' | 'dark' | 'system';
export type ResolvedTheme = 'light' | 'dark';

export interface ColorPalette {
  primary: string;
  primaryDark: string;
  primarySoft: string;
  onPrimary: string;
  link: string;
  canvas: string;
  surface: string;
  surfaceSoft: string;
  ink: string;
  muted: string;
  line: string;
  heroBg: string;
  heroInk: string;
  heroMuted: string;
  danger: string;
  dangerSoft: string;
  warning: string;
  warningSoft: string;
  success: string;
  successSoft: string;
}

export const LIGHT_COLORS: ColorPalette = {
  primary: '#4ADE80',
  primaryDark: '#22C55E',
  primarySoft: '#DCFCE7',
  onPrimary: '#072114',
  link: '#15803D',
  canvas: '#F4FAF6',
  surface: '#FFFFFF',
  surfaceSoft: '#ECF7F0',
  ink: '#10231B',
  muted: '#52685E',
  line: '#D4E8DC',
  heroBg: '#0D2418',
  heroInk: '#FFFFFF',
  heroMuted: 'rgba(236, 253, 245, 0.82)',
  danger: '#DC2626',
  dangerSoft: '#FEF2F2',
  warning: '#D97706',
  warningSoft: '#FFFBEB',
  success: '#15803D',
  successSoft: '#DCFCE7',
};

export const DARK_COLORS: ColorPalette = {
  primary: '#4ADE80',
  primaryDark: '#22C55E',
  primarySoft: 'rgba(74, 222, 128, 0.16)',
  onPrimary: '#072114',
  link: '#86EFAC',
  canvas: '#0B1410',
  surface: '#122019',
  surfaceSoft: '#192C23',
  ink: '#ECFDF5',
  muted: '#94B2A3',
  line: '#223A2E',
  heroBg: '#07120C',
  heroInk: '#ECFDF5',
  heroMuted: 'rgba(236, 253, 245, 0.80)',
  danger: '#EF4444',
  dangerSoft: 'rgba(239, 68, 68, 0.14)',
  warning: '#F59E0B',
  warningSoft: 'rgba(245, 158, 11, 0.16)',
  success: '#4ADE80',
  successSoft: 'rgba(74, 222, 128, 0.16)',
};

export const RADII = {
  sm: 12,
  md: 18,
  lg: 26,
  pill: 999,
} as const;

export const SPACING = {
  xs: 4,
  sm: 8,
  md: 12,
  lg: 16,
  xl: 20,
  xxl: 24,
} as const;

export const FONTS = {
  regular: 'Inter_400Regular',
  medium: 'Inter_500Medium',
  semibold: 'Inter_600SemiBold',
  bold: 'Inter_700Bold',
} as const;

/**
 * Ambient card elevation matching web `--sp-shadow` in Light and Dark modes.
 */
export function getCardShadow(isDark: boolean): ViewStyle {
  if (Platform.OS === 'android') {
    return {
      elevation: isDark ? 4 : 3,
    };
  }
  return {
    shadowColor: isDark ? '#000000' : '#10231B',
    shadowOffset: { width: 0, height: isDark ? 8 : 6 },
    shadowOpacity: isDark ? 0.45 : 0.08,
    shadowRadius: isDark ? 16 : 14,
  };
}
