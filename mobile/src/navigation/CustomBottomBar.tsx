import React from 'react';
import { Platform, Pressable, StyleSheet, Text, View } from 'react-native';
import type { BottomTabBarProps } from '@react-navigation/bottom-tabs';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { Ionicons } from '@expo/vector-icons';
import { useTheme } from '../theme/ThemeContext';
import { FONTS, RADII, SPACING } from '../theme/tokens';
import type { IoniconName } from '../types/parkingPlot';
import type { MainTabParamList } from './types';

export type PlaceholderTabRoute = 'Favorites' | 'QRScanner' | 'Activity';

interface CustomBottomBarProps extends BottomTabBarProps {
  onPlaceholderPress: (route: PlaceholderTabRoute) => void;
}

const TAB_CONFIG: Record<
  keyof MainTabParamList,
  {
    label: string;
    activeIcon: IoniconName;
    inactiveIcon: IoniconName;
    isCenterQr?: boolean;
    isPlaceholder?: boolean;
  }
> = {
  Main: {
    label: 'Main',
    activeIcon: 'home',
    inactiveIcon: 'home-outline',
  },
  Favorites: {
    label: 'Favorites',
    activeIcon: 'heart',
    inactiveIcon: 'heart-outline',
    isPlaceholder: true,
  },
  QRScanner: {
    label: 'QR Scanner',
    activeIcon: 'qr-code-outline',
    inactiveIcon: 'qr-code-outline',
    isCenterQr: true,
    isPlaceholder: true,
  },
  Activity: {
    label: 'Activity',
    activeIcon: 'time',
    inactiveIcon: 'time-outline',
    isPlaceholder: true,
  },
  Profile: {
    label: 'Profile',
    activeIcon: 'person',
    inactiveIcon: 'person-outline',
  },
};

export function CustomBottomBar({
  state,
  navigation,
  onPlaceholderPress,
}: CustomBottomBarProps) {
  const { colors, isDark } = useTheme();
  const insets = useSafeAreaInsets();
  const bottomPad = Math.max(insets.bottom, SPACING.sm);

  return (
    <View
      style={[
        styles.wrapper,
        {
          backgroundColor: colors.surface,
          borderTopColor: colors.line,
          paddingBottom: bottomPad,
        },
      ]}
    >
      <View style={styles.row}>
        {state.routes.map((route, index) => {
          const routeName = route.name as keyof MainTabParamList;
          const cfg = TAB_CONFIG[routeName];
          const isFocused = state.index === index;

          const handlePress = () => {
            if (cfg.isPlaceholder) {
              onPlaceholderPress(routeName as PlaceholderTabRoute);
              return;
            }
            const event = navigation.emit({
              type: 'tabPress',
              target: route.key,
              canPreventDefault: true,
            });
            if (!isFocused && !event.defaultPrevented) {
              navigation.navigate(route.name);
            }
          };

          if (cfg.isCenterQr) {
            return (
              <Pressable
                key={route.key}
                onPress={handlePress}
                accessibilityRole="button"
                accessibilityLabel={cfg.label}
                style={({ pressed }) => [
                  styles.slot,
                  styles.qrSlot,
                  { opacity: pressed ? 0.9 : 1 },
                ]}
              >
                <View
                  style={[
                    styles.qrFab,
                    {
                      backgroundColor: colors.primary,
                      borderColor: colors.canvas,
                    },
                    Platform.OS === 'android'
                      ? { elevation: 7 }
                      : {
                          shadowColor: isDark ? '#000000' : colors.primaryDark,
                          shadowOffset: { width: 0, height: 6 },
                          shadowOpacity: isDark ? 0.55 : 0.38,
                          shadowRadius: 10,
                        },
                  ]}
                >
                  <Ionicons name={cfg.activeIcon} size={26} color={colors.onPrimary} />
                </View>
                <Text
                  numberOfLines={1}
                  style={[styles.label, styles.qrLabel, { color: colors.ink }]}
                >
                  {cfg.label}
                </Text>
              </Pressable>
            );
          }

          const iconColor = isFocused ? colors.link : colors.muted;
          const labelColor = isFocused ? colors.link : colors.muted;

          return (
            <Pressable
              key={route.key}
              onPress={handlePress}
              accessibilityRole="button"
              accessibilityState={{ selected: isFocused }}
              accessibilityLabel={cfg.label}
              style={({ pressed }) => [styles.slot, { opacity: pressed ? 0.8 : 1 }]}
            >
              <View
                style={[
                  styles.iconPill,
                  {
                    backgroundColor: isFocused ? colors.primarySoft : 'transparent',
                  },
                ]}
              >
                <Ionicons
                  name={isFocused ? cfg.activeIcon : cfg.inactiveIcon}
                  size={22}
                  color={iconColor}
                />
              </View>
              <Text
                numberOfLines={1}
                style={[
                  styles.label,
                  {
                    color: labelColor,
                    fontFamily: isFocused ? FONTS.semibold : FONTS.medium,
                  },
                ]}
              >
                {cfg.label}
              </Text>
            </Pressable>
          );
        })}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  wrapper: {
    borderTopWidth: 1,
    paddingTop: SPACING.xs + 2,
    overflow: 'visible',
  },
  row: {
    flexDirection: 'row',
    alignItems: 'flex-end',
    justifyContent: 'space-between',
    paddingHorizontal: SPACING.xs,
    overflow: 'visible',
  },
  slot: {
    flex: 1,
    minHeight: 54,
    alignItems: 'center',
    justifyContent: 'center',
    gap: 3,
  },
  iconPill: {
    width: 48,
    height: 34,
    borderRadius: RADII.pill,
    alignItems: 'center',
    justifyContent: 'center',
  },
  qrSlot: {
    overflow: 'visible',
  },
  qrFab: {
    width: 58,
    height: 58,
    borderRadius: 29,
    borderWidth: 3,
    marginTop: -22,
    alignItems: 'center',
    justifyContent: 'center',
  },
  label: {
    fontFamily: FONTS.medium,
    fontSize: 11,
  },
  qrLabel: {
    fontFamily: FONTS.bold,
    marginTop: 1,
  },
});
