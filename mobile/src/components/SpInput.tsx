import React, { useState } from 'react';
import {
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
  type TextInputProps,
} from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useTheme } from '../theme/ThemeContext';
import { FONTS, RADII, SPACING } from '../theme/tokens';
import type { IoniconName } from '../types/parkingPlot';

interface SpInputProps extends Omit<TextInputProps, 'style'> {
  label: string;
  icon?: IoniconName;
  error?: string;
  isPassword?: boolean;
  rightSlot?: React.ReactNode;
}

export function SpInput({
  label,
  icon,
  error,
  isPassword = false,
  rightSlot,
  ...inputProps
}: SpInputProps) {
  const { colors } = useTheme();
  const [focused, setFocused] = useState(false);
  const [hidden, setHidden] = useState(isPassword);

  const borderColor = error
    ? colors.danger
    : focused
      ? colors.primary
      : colors.line;

  return (
    <View style={styles.field}>
      <Text style={[styles.label, { color: colors.muted }]}>{label}</Text>
      <View
        style={[
          styles.inputWrap,
          {
            backgroundColor: focused ? colors.surface : colors.surfaceSoft,
            borderColor,
          },
        ]}
      >
        {icon ? (
          <Ionicons
            name={icon}
            size={18}
            color={focused ? colors.link : colors.muted}
            style={styles.leftIcon}
          />
        ) : null}
        <TextInput
          {...inputProps}
          secureTextEntry={isPassword ? hidden : inputProps.secureTextEntry}
          placeholderTextColor={colors.muted}
          onFocus={(e) => {
            setFocused(true);
            inputProps.onFocus?.(e);
          }}
          onBlur={(e) => {
            setFocused(false);
            inputProps.onBlur?.(e);
          }}
          style={[
            styles.input,
            { color: colors.ink },
            !icon && styles.inputNoLeftIcon,
          ]}
        />
        {isPassword ? (
          <Pressable
            onPress={() => setHidden((prev) => !prev)}
            hitSlop={10}
            accessibilityRole="button"
            accessibilityLabel={hidden ? 'Show password' : 'Hide password'}
            style={styles.eyeButton}
          >
            <Ionicons
              name={hidden ? 'eye-outline' : 'eye-off-outline'}
              size={19}
              color={colors.muted}
            />
          </Pressable>
        ) : null}
        {rightSlot}
      </View>
      {error ? (
        <View style={styles.errorRow}>
          <Ionicons name="alert-circle-outline" size={14} color={colors.danger} />
          <Text style={[styles.errorText, { color: colors.danger }]}>{error}</Text>
        </View>
      ) : null}
    </View>
  );
}

const styles = StyleSheet.create({
  field: {
    marginBottom: SPACING.lg,
  },
  label: {
    fontFamily: FONTS.semibold,
    fontSize: 11.5,
    letterSpacing: 0.7,
    textTransform: 'uppercase',
    marginBottom: 6,
  },
  inputWrap: {
    minHeight: 48,
    borderWidth: 1.5,
    borderRadius: RADII.sm,
    flexDirection: 'row',
    alignItems: 'center',
    paddingRight: SPACING.sm,
  },
  leftIcon: {
    marginLeft: SPACING.md,
    marginRight: SPACING.sm,
  },
  input: {
    flex: 1,
    height: 46,
    fontFamily: FONTS.regular,
    fontSize: 14.5,
    paddingHorizontal: 0,
  },
  inputNoLeftIcon: {
    paddingLeft: SPACING.md,
  },
  eyeButton: {
    padding: 6,
  },
  errorRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
    marginTop: 5,
  },
  errorText: {
    fontFamily: FONTS.medium,
    fontSize: 12,
  },
});
