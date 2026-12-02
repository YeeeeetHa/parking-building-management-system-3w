import React from 'react';
import { Modal, Pressable, StyleSheet, Text, View } from 'react-native';
import { Ionicons } from '@expo/vector-icons';
import { useTheme } from '../theme/ThemeContext';
import { FONTS, RADII, SPACING, getCardShadow } from '../theme/tokens';
import type { IoniconName } from '../types/parkingPlot';
import { SpButton } from './SpButton';

export interface ComingSoonPayload {
  title: string;
  message: string;
  icon?: IoniconName;
}

interface ComingSoonModalProps {
  visible: boolean;
  payload: ComingSoonPayload | null;
  onClose: () => void;
}

export function ComingSoonModal({ visible, payload, onClose }: ComingSoonModalProps) {
  const { colors, isDark } = useTheme();

  return (
    <Modal
      visible={visible}
      transparent
      animationType="fade"
      statusBarTranslucent
      onRequestClose={onClose}
    >
      <Pressable style={styles.backdrop} onPress={onClose}>
        <Pressable
          onPress={(e) => e.stopPropagation()}
          style={[
            styles.card,
            getCardShadow(isDark),
            {
              backgroundColor: colors.surface,
              borderColor: colors.line,
            },
          ]}
        >
          <View style={[styles.iconCircle, { backgroundColor: colors.primarySoft }]}>
            <Ionicons
              name={payload?.icon ?? 'sparkles-outline'}
              size={28}
              color={colors.link}
            />
          </View>

          <View style={[styles.badge, { backgroundColor: colors.warningSoft }]}>
            <Text style={[styles.badgeText, { color: colors.warning }]}>Coming Soon</Text>
          </View>

          <Text style={[styles.title, { color: colors.ink }]}>
            {payload?.title ?? 'Feature in Progress'}
          </Text>

          <Text style={[styles.message, { color: colors.muted }]}>
            {payload?.message ??
              'This feature is currently under active development for an upcoming SmartParking mobile release.'}
          </Text>

          <SpButton title="Got it" onPress={onClose} style={styles.button} />
        </Pressable>
      </Pressable>
    </Modal>
  );
}

const styles = StyleSheet.create({
  backdrop: {
    flex: 1,
    backgroundColor: 'rgba(7, 18, 12, 0.56)',
    alignItems: 'center',
    justifyContent: 'center',
    padding: SPACING.xl,
  },
  card: {
    width: '100%',
    maxWidth: 360,
    borderRadius: RADII.lg,
    borderWidth: 1,
    padding: SPACING.xxl,
    alignItems: 'center',
  },
  iconCircle: {
    width: 60,
    height: 60,
    borderRadius: RADII.pill,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: SPACING.md,
  },
  badge: {
    paddingHorizontal: SPACING.md,
    paddingVertical: 4,
    borderRadius: RADII.pill,
    marginBottom: SPACING.sm,
  },
  badgeText: {
    fontFamily: FONTS.semibold,
    fontSize: 11.5,
    letterSpacing: 0.4,
    textTransform: 'uppercase',
  },
  title: {
    fontFamily: FONTS.bold,
    fontSize: 19,
    textAlign: 'center',
    marginBottom: SPACING.sm,
  },
  message: {
    fontFamily: FONTS.regular,
    fontSize: 14,
    lineHeight: 20,
    textAlign: 'center',
    marginBottom: SPACING.xl,
  },
  button: {
    width: '100%',
  },
});
