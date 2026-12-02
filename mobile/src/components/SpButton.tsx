import React from 'react';
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  type StyleProp,
  type ViewStyle,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useTheme } from '../theme/ThemeContext';
import { FONTS, RADII, SPACING } from '../theme/tokens';
import type { IoniconName } from '../types/parkingPlot';

export type SpButtonVariant = 'primary' | 'secondary' | 'outline' | 'danger';

interface SpButtonProps {
  title: string;
  onPress: () => void;
  variant?: SpButtonVariant;
  icon?: IoniconName;
  loading?: boolean;
  disabled?: boolean;
  compact?: boolean;
  style?: StyleProp<ViewStyle>;
}

export function SpButton({
  title,
  onPress,
  variant = 'primary',
  icon,
  loading = false,
  disabled = false,
  compact = false,
  style,
}: SpButtonProps) {
  const { colors } = useTheme();
  const isDisabled = disabled || loading;

  const getContainerColors = (pressed: boolean): ViewStyle => {
    switch (variant) {
      case 'primary':
        return {
          backgroundColor: pressed ? colors.primaryDark : colors.primary,
          borderColor: pressed ? colors.primaryDark : colors.primary,
        };
      case 'secondary':
        return {
          backgroundColor: pressed ? colors.line : colors.surfaceSoft,
          borderColor: colors.line,
        };
      case 'outline':
        return {
          backgroundColor: pressed ? colors.primarySoft : colors.surface,
          borderColor: colors.line,
        };
      case 'danger':
        return {
          backgroundColor: pressed ? colors.dangerSoft : 'transparent',
          borderColor: colors.danger,
        };
    }
  };

  const textColor =
    variant === 'primary'
      ? colors.onPrimary
      : variant === 'danger'
        ? colors.danger
        : colors.ink;

  return (
    <Pressable
      onPress={onPress}
      disabled={isDisabled}
      accessibilityRole="button"
      accessibilityState={{ disabled: isDisabled, busy: loading }}
      style={({ pressed }) => [
        styles.base,
        compact && styles.compact,
        getContainerColors(pressed),
        isDisabled && styles.disabled,
        style,
      ]}
    >
      {loading ? (
        <ActivityIndicator size="small" color={textColor} />
      ) : (
        <>
          {icon ? <Ionicons name={icon} size={compact ? 16 : 18} color={textColor} /> : null}
          <Text style={[styles.label, compact && styles.compactLabel, { color: textColor }]}>
            {title}
          </Text>
        </>
      )}
    </Pressable>
  );
}

const styles = StyleSheet.create({
  base: {
    height: 48,
    borderRadius: RADII.sm,
    borderWidth: 1.5,
    paddingHorizontal: SPACING.lg,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: SPACING.sm,
  },
  compact: {
    height: 38,
    paddingHorizontal: SPACING.md,
  },
  disabled: {
    opacity: 0.58,
  },
  label: {
    fontFamily: FONTS.bold,
    fontSize: 15,
  },
  compactLabel: {
    fontFamily: FONTS.semibold,
    fontSize: 13,
  },
});
