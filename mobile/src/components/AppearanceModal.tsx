import React from 'react';
import { Modal, Pressable, StyleSheet, Text, View } from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useTheme } from '../theme/ThemeContext';
import { FONTS, RADII, SPACING, getCardShadow, type ThemePreference } from '../theme/tokens';
import type { IoniconName } from '../types/parkingPlot';
import { SpButton } from './SpButton';

interface AppearanceModalProps {
  visible: boolean;
  onClose: () => void;
}

const OPTIONS: ReadonlyArray<{
  value: ThemePreference;
  title: string;
  subtitle: string;
  icon: IoniconName;
}> = [
  {
    value: 'light',
    title: 'Light Mode',
    subtitle: 'Crisp mint-white canvas (#F4FAF6) & pure white cards',
    icon: 'sunny-outline',
  },
  {
    value: 'dark',
    title: 'Dark Mode',
    subtitle: 'Deep forest night surface (#0B1410) for low-light driving',
    icon: 'moon-outline',
  },
  {
    value: 'system',
    title: 'Match System',
    subtitle: 'Automatically follows your device appearance settings',
    icon: 'phone-portrait-outline',
  },
];

export function AppearanceModal({ visible, onClose }: AppearanceModalProps) {
  const { preference, resolvedTheme, colors, isDark, setPreference } = useTheme();

  return (
    <Modal
      visible={visible}
      transparent
      animationType="slide"
      statusBarTranslucent
      onRequestClose={onClose}
    >
      <Pressable style={styles.backdrop} onPress={onClose}>
        <Pressable
          onPress={(e) => e.stopPropagation()}
          style={[
            styles.sheet,
            getCardShadow(isDark),
            {
              backgroundColor: colors.surface,
              borderColor: colors.line,
            },
          ]}
        >
          <View style={[styles.handle, { backgroundColor: colors.line }]} />

          <View style={styles.headerRow}>
            <View>
              <Text style={[styles.title, { color: colors.ink }]}>Appearance</Text>
              <Text style={[styles.subtitle, { color: colors.muted }]}>
                Active theme: {resolvedTheme === 'dark' ? 'Dark' : 'Light'}
              </Text>
            </View>
            <Pressable
              onPress={onClose}
              hitSlop={10}
              accessibilityRole="button"
              accessibilityLabel="Close appearance settings"
              style={[styles.closeBtn, { backgroundColor: colors.surfaceSoft }]}
            >
              <Ionicons name="close" size={18} color={colors.ink} />
            </Pressable>
          </View>

          <View style={styles.optionsList}>
            {OPTIONS.map((opt) => {
              const selected = preference === opt.value;
              return (
                <Pressable
                  key={opt.value}
                  onPress={() => setPreference(opt.value)}
                  accessibilityRole="radio"
                  accessibilityState={{ selected }}
                  style={({ pressed }) => [
                    styles.optionCard,
                    {
                      backgroundColor: selected ? colors.primarySoft : colors.surfaceSoft,
                      borderColor: selected ? colors.primary : colors.line,
                      opacity: pressed ? 0.9 : 1,
                    },
                  ]}
                >
                  <View
                    style={[
                      styles.optionIconWrap,
                      {
                        backgroundColor: selected ? colors.primary : colors.surface,
                      },
                    ]}
                  >
                    <Ionicons
                      name={opt.icon}
                      size={20}
                      color={selected ? colors.onPrimary : colors.ink}
                    />
                  </View>

                  <View style={styles.optionTextWrap}>
                    <Text style={[styles.optionTitle, { color: colors.ink }]}>
                      {opt.title}
                    </Text>
                    <Text style={[styles.optionSub, { color: colors.muted }]}>
                      {opt.subtitle}
                    </Text>
                  </View>

                  <Ionicons
                    name={selected ? 'checkmark-circle' : 'ellipse-outline'}
                    size={22}
                    color={selected ? colors.link : colors.muted}
                  />
                </Pressable>
              );
            })}
          </View>

          <SpButton title="Done" onPress={onClose} />
        </Pressable>
      </Pressable>
    </Modal>
  );
}

const styles = StyleSheet.create({
  backdrop: {
    flex: 1,
    backgroundColor: 'rgba(7, 18, 12, 0.56)',
    justifyContent: 'flex-end',
  },
  sheet: {
    borderTopLeftRadius: RADII.lg,
    borderTopRightRadius: RADII.lg,
    borderWidth: 1,
    borderBottomWidth: 0,
    paddingHorizontal: SPACING.xl,
    paddingTop: SPACING.sm,
    paddingBottom: SPACING.xxl + 8,
  },
  handle: {
    width: 40,
    height: 4,
    borderRadius: RADII.pill,
    alignSelf: 'center',
    marginBottom: SPACING.lg,
  },
  headerRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: SPACING.lg,
  },
  title: {
    fontFamily: FONTS.bold,
    fontSize: 20,
  },
  subtitle: {
    fontFamily: FONTS.regular,
    fontSize: 13,
    marginTop: 2,
  },
  closeBtn: {
    width: 34,
    height: 34,
    borderRadius: RADII.pill,
    alignItems: 'center',
    justifyContent: 'center',
  },
  optionsList: {
    gap: SPACING.md,
    marginBottom: SPACING.xl,
  },
  optionCard: {
    flexDirection: 'row',
    alignItems: 'center',
    padding: SPACING.md + 2,
    borderRadius: RADII.md,
    borderWidth: 1.5,
    gap: SPACING.md,
  },
  optionIconWrap: {
    width: 40,
    height: 40,
    borderRadius: RADII.sm,
    alignItems: 'center',
    justifyContent: 'center',
  },
  optionTextWrap: {
    flex: 1,
  },
  optionTitle: {
    fontFamily: FONTS.bold,
    fontSize: 15,
  },
  optionSub: {
    fontFamily: FONTS.regular,
    fontSize: 12.5,
    marginTop: 2,
    lineHeight: 17,
  },
});
