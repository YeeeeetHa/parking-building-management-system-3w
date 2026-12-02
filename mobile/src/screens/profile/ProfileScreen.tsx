import React, { useCallback, useState } from 'react';
import {
  Image,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useFocusEffect } from '@react-navigation/native';
import { Ionicons } from '@expo/vector-icons';
import { resolveAssetUrl } from '../../api/client';
import { AppearanceModal } from '../../components/AppearanceModal';
import { ComingSoonModal, type ComingSoonPayload } from '../../components/ComingSoonModal';
import { SpButton } from '../../components/SpButton';
import { useAuth } from '../../context/AuthContext';
import { useTheme } from '../../theme/ThemeContext';
import { FONTS, RADII, SPACING, getCardShadow } from '../../theme/tokens';
import type { IoniconName } from '../../types/parkingPlot';

const PLACEHOLDER_ROWS: ReadonlyArray<{
  key: string;
  label: string;
  icon: IoniconName;
  modal: ComingSoonPayload;
}> = [
  {
    key: 'settings',
    label: 'Settings',
    icon: 'settings-outline',
    modal: {
      title: 'App Settings',
      message:
        'Notification preferences, default vehicle selection, and account controls are coming soon.',
      icon: 'settings-outline',
    },
  },
  {
    key: 'policy',
    label: 'Policy',
    icon: 'shield-checkmark-outline',
    modal: {
      title: 'Privacy Policy',
      message: 'Our in-app Privacy Policy viewer is coming in the next mobile update.',
      icon: 'shield-checkmark-outline',
    },
  },
  {
    key: 'tos',
    label: 'Terms of Service',
    icon: 'document-text-outline',
    modal: {
      title: 'Terms of Service',
      message: 'The mobile Terms of Service viewer is coming soon.',
      icon: 'document-text-outline',
    },
  },
  {
    key: 'help',
    label: 'Help & Support',
    icon: 'help-circle-outline',
    modal: {
      title: 'Help & Support',
      message: '24/7 support tickets and live chat assistance are coming soon.',
      icon: 'help-circle-outline',
    },
  },
  {
    key: 'docs',
    label: 'Documentation',
    icon: 'book-outline',
    modal: {
      title: 'Documentation',
      message: 'Driver & Parking Owner mobile guides are coming soon.',
      icon: 'book-outline',
    },
  },
];

function formatMemberSince(raw?: string): string {
  if (!raw) return 'Active Member';
  const parsed = new Date(raw);
  if (Number.isNaN(parsed.getTime())) return 'Active Member';
  return parsed.toLocaleDateString('en-US', { month: 'short', year: 'numeric' });
}

export function ProfileScreen() {
  const { colors, isDark, preference } = useTheme();
  const { account, accountType, logout, refreshProfile } = useAuth();

  const [appearanceOpen, setAppearanceOpen] = useState(false);
  const [soonPayload, setSoonPayload] = useState<ComingSoonPayload | null>(null);
  const [signingOut, setSigningOut] = useState(false);

  useFocusEffect(
    useCallback(() => {
      void refreshProfile().catch(() => {
        // Keep cached AuthContext snapshot if offline
      });
    }, [refreshProfile]),
  );

  const handleSignOut = async () => {
    setSigningOut(true);
    try {
      await logout();
    } finally {
      setSigningOut(false);
    }
  };

  const avatarUri = resolveAssetUrl(account?.profilePicture);
  const displayName = account?.name?.trim() || 'SmartParking User';
  const initial = displayName.charAt(0).toUpperCase();
  const roleLabel = account?.accountType || accountType || 'CUSTOMER';
  const statusLabel = account?.status || 'ACTIVE';
  const addressOrBiz =
    account?.businessName?.trim() || account?.address?.trim() || 'Not specified';

  const preferenceBadge =
    preference === 'light' ? 'Light' : preference === 'dark' ? 'Dark' : 'System';

  return (
    <SafeAreaView
      edges={['top', 'left', 'right']}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      {/* TOP 50% (flex: 1) — Account Information Card */}
      <View style={styles.topHalf}>
        <View
          style={[
            styles.accountCard,
            getCardShadow(isDark),
            {
              backgroundColor: colors.surface,
              borderColor: colors.line,
            },
          ]}
        >
          <ScrollView
            showsVerticalScrollIndicator={false}
            contentContainerStyle={styles.topCardScroll}
          >
            <View style={styles.identityRow}>
              {avatarUri ? (
                <Image source={{ uri: avatarUri }} style={styles.avatarImage} />
              ) : (
                <View style={[styles.avatarFallback, { backgroundColor: colors.primary }]}>
                  <Text style={[styles.avatarInitial, { color: colors.onPrimary }]}>
                    {initial}
                  </Text>
                </View>
              )}

              <View style={styles.identityTextCol}>
                <View style={styles.nameStatusRow}>
                  <Text style={[styles.fullName, { color: colors.ink }]} numberOfLines={1}>
                    {displayName}
                  </Text>
                  <View style={[styles.statusChip, { backgroundColor: colors.successSoft }]}>
                    <Text style={[styles.statusChipText, { color: colors.success }]}>
                      {statusLabel}
                    </Text>
                  </View>
                </View>

                <View style={styles.roleEmailRow}>
                  <View style={[styles.roleChip, { backgroundColor: colors.primarySoft }]}>
                    <Text style={[styles.roleChipText, { color: colors.link }]}>
                      {roleLabel}
                    </Text>
                  </View>
                </View>

                <Text style={[styles.emailText, { color: colors.muted }]} numberOfLines={1}>
                  {account?.email || '—'}
                </Text>
              </View>
            </View>

            <View style={[styles.metaBlock, { borderTopColor: colors.line }]}>
              <View style={styles.metaRow}>
                <Ionicons name="call-outline" size={15} color={colors.muted} />
                <Text style={[styles.metaLabel, { color: colors.muted }]}>Phone:</Text>
                <Text style={[styles.metaValue, { color: colors.ink }]} numberOfLines={1}>
                  {account?.phone?.trim() || 'Not added'}
                </Text>
              </View>

              <View style={styles.metaRow}>
                <Ionicons name="location-outline" size={15} color={colors.muted} />
                <Text style={[styles.metaLabel, { color: colors.muted }]}>
                  {roleLabel === 'PARKING_OWNER' ? 'Business:' : 'Address:'}
                </Text>
                <Text style={[styles.metaValue, { color: colors.ink }]} numberOfLines={1}>
                  {addressOrBiz}
                </Text>
              </View>

              <View style={styles.metaRow}>
                <Ionicons name="calendar-outline" size={15} color={colors.muted} />
                <Text style={[styles.metaLabel, { color: colors.muted }]}>Member Since:</Text>
                <Text style={[styles.metaValue, { color: colors.ink }]}>
                  {formatMemberSince(account?.createdAt)}
                </Text>
              </View>
            </View>
          </ScrollView>

          <SpButton
            title="Sign Out"
            variant="danger"
            icon="log-out-outline"
            compact
            loading={signingOut}
            onPress={handleSignOut}
          />
        </View>
      </View>

      {/* BOTTOM 50% (flex: 1) — Preferences & Support Actions */}
      <View style={styles.bottomHalf}>
        <ScrollView
          showsVerticalScrollIndicator={false}
          contentContainerStyle={styles.bottomScroll}
        >
          <View
            style={[
              styles.actionsCard,
              getCardShadow(isDark),
              {
                backgroundColor: colors.surface,
                borderColor: colors.line,
              },
            ]}
          >
            {/* 1. Functional Appearance Switcher */}
            <Pressable
              onPress={() => setAppearanceOpen(true)}
              accessibilityRole="button"
              style={({ pressed }) => [
                styles.actionRow,
                {
                  borderBottomColor: colors.line,
                  borderBottomWidth: 1,
                  backgroundColor: pressed ? colors.surfaceSoft : 'transparent',
                },
              ]}
            >
              <View style={[styles.actionIconWrap, { backgroundColor: colors.primarySoft }]}>
                <Ionicons name="color-palette-outline" size={19} color={colors.link} />
              </View>
              <Text style={[styles.actionLabel, { color: colors.ink }]}>Appearance</Text>
              <View style={[styles.modePill, { backgroundColor: colors.primarySoft }]}>
                <Text style={[styles.modePillText, { color: colors.link }]}>
                  {preferenceBadge}
                </Text>
              </View>
              <Ionicons name="chevron-forward" size={18} color={colors.muted} />
            </Pressable>

            {/* 2–6. Placeholder Rows */}
            {PLACEHOLDER_ROWS.map((row, idx) => {
              const isLast = idx === PLACEHOLDER_ROWS.length - 1;
              return (
                <Pressable
                  key={row.key}
                  onPress={() => setSoonPayload(row.modal)}
                  accessibilityRole="button"
                  style={({ pressed }) => [
                    styles.actionRow,
                    !isLast && {
                      borderBottomColor: colors.line,
                      borderBottomWidth: 1,
                    },
                    {
                      backgroundColor: pressed ? colors.surfaceSoft : 'transparent',
                    },
                  ]}
                >
                  <View
                    style={[styles.actionIconWrap, { backgroundColor: colors.surfaceSoft }]}
                  >
                    <Ionicons name={row.icon} size={19} color={colors.muted} />
                  </View>
                  <Text style={[styles.actionLabel, { color: colors.ink }]}>{row.label}</Text>
                  <View style={[styles.soonPill, { backgroundColor: colors.surfaceSoft }]}>
                    <Text style={[styles.soonPillText, { color: colors.muted }]}>Soon</Text>
                  </View>
                  <Ionicons name="chevron-forward" size={18} color={colors.muted} />
                </Pressable>
              );
            })}
          </View>
        </ScrollView>
      </View>

      <AppearanceModal visible={appearanceOpen} onClose={() => setAppearanceOpen(false)} />

      <ComingSoonModal
        visible={Boolean(soonPayload)}
        payload={soonPayload}
        onClose={() => setSoonPayload(null)}
      />
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: {
    flex: 1,
  },
  topHalf: {
    flex: 1,
    paddingHorizontal: SPACING.lg,
    paddingTop: SPACING.md,
    paddingBottom: SPACING.sm,
  },
  accountCard: {
    flex: 1,
    borderRadius: RADII.md,
    borderWidth: 1,
    padding: SPACING.lg,
    justifyContent: 'space-between',
    gap: SPACING.sm,
  },
  topCardScroll: {
    flexGrow: 1,
    justifyContent: 'center',
    gap: SPACING.md,
  },
  identityRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: SPACING.md,
  },
  avatarImage: {
    width: 64,
    height: 64,
    borderRadius: 32,
  },
  avatarFallback: {
    width: 64,
    height: 64,
    borderRadius: 32,
    alignItems: 'center',
    justifyContent: 'center',
  },
  avatarInitial: {
    fontFamily: FONTS.bold,
    fontSize: 26,
  },
  identityTextCol: {
    flex: 1,
    gap: 4,
  },
  nameStatusRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: SPACING.sm,
  },
  fullName: {
    fontFamily: FONTS.bold,
    fontSize: 17,
    flex: 1,
  },
  statusChip: {
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: RADII.pill,
  },
  statusChipText: {
    fontFamily: FONTS.bold,
    fontSize: 10.5,
  },
  roleEmailRow: {
    flexDirection: 'row',
    alignItems: 'center',
  },
  roleChip: {
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: RADII.pill,
  },
  roleChipText: {
    fontFamily: FONTS.semibold,
    fontSize: 11,
  },
  emailText: {
    fontFamily: FONTS.regular,
    fontSize: 13,
  },
  metaBlock: {
    borderTopWidth: 1,
    paddingTop: SPACING.sm + 2,
    gap: 7,
  },
  metaRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
  },
  metaLabel: {
    fontFamily: FONTS.medium,
    fontSize: 12.5,
  },
  metaValue: {
    fontFamily: FONTS.semibold,
    fontSize: 12.5,
    flex: 1,
  },
  bottomHalf: {
    flex: 1,
    paddingHorizontal: SPACING.lg,
    paddingTop: SPACING.xs,
    paddingBottom: SPACING.md,
  },
  bottomScroll: {
    flexGrow: 1,
  },
  actionsCard: {
    borderRadius: RADII.md,
    borderWidth: 1,
    overflow: 'hidden',
  },
  actionRow: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: SPACING.md + 2,
    paddingVertical: SPACING.md,
    gap: SPACING.md,
  },
  actionIconWrap: {
    width: 34,
    height: 34,
    borderRadius: RADII.sm - 2,
    alignItems: 'center',
    justifyContent: 'center',
  },
  actionLabel: {
    flex: 1,
    fontFamily: FONTS.semibold,
    fontSize: 14.5,
  },
  modePill: {
    paddingHorizontal: 10,
    paddingVertical: 3,
    borderRadius: RADII.pill,
  },
  modePillText: {
    fontFamily: FONTS.semibold,
    fontSize: 11.5,
  },
  soonPill: {
    paddingHorizontal: 9,
    paddingVertical: 3,
    borderRadius: RADII.pill,
  },
  soonPillText: {
    fontFamily: FONTS.semibold,
    fontSize: 11,
  },
});
