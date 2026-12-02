import React, { useState } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { useNavigation, type CompositeNavigationProp } from '@react-navigation/native';
import type { BottomTabNavigationProp } from '@react-navigation/bottom-tabs';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { Ionicons } from '@expo/vector-icons';
import { ComingSoonModal, type ComingSoonPayload } from '../../components/ComingSoonModal';
import { useAuth } from '../../context/AuthContext';
import type { AppStackParamList, MainTabParamList } from '../../navigation/types';
import { useTheme } from '../../theme/ThemeContext';
import { FONTS, RADII, SPACING, getCardShadow } from '../../theme/tokens';
import type { IoniconName } from '../../types/parkingPlot';

type MainNavProp = CompositeNavigationProp<
  BottomTabNavigationProp<MainTabParamList, 'Main'>,
  NativeStackNavigationProp<AppStackParamList>
>;

function formatRoleLabel(type?: string | null): string {
  switch (type) {
    case 'PARKING_OWNER':
      return 'Parking Owner';
    case 'ADMIN':
      return 'Administrator';
    default:
      return 'Customer';
  }
}

export function MainHomeScreen() {
  const navigation = useNavigation<MainNavProp>();
  const { colors, isDark } = useTheme();
  const { account, accountType, profileCompleted } = useAuth();
  const [soonPayload, setSoonPayload] = useState<ComingSoonPayload | null>(null);

  const firstName = (account?.name || 'Driver').trim().split(/\s+/)[0] || 'Driver';

  const placeholderActions: ReadonlyArray<{
    id: string;
    title: string;
    subtitle: string;
    icon: IoniconName;
    modal: ComingSoonPayload;
  }> = [
    {
      id: 'feedback',
      title: 'Submit Feedback',
      subtitle: 'Rate parking facilities',
      icon: 'chatbubble-ellipses-outline',
      modal: {
        title: 'Submit Feedback',
        message:
          'Feedback submission and rating history will arrive in an upcoming mobile release.',
        icon: 'chatbubble-ellipses-outline',
      },
    },
    {
      id: 'report',
      title: 'Report',
      subtitle: 'Flag lot or gate issues',
      icon: 'flag-outline',
      modal: {
        title: 'Report an Issue',
        message:
          'Report parking violations, pricing mismatches, or gate problems directly from mobile soon.',
        icon: 'flag-outline',
      },
    },
    {
      id: 'info',
      title: 'Info',
      subtitle: 'Platform guide & hours',
      icon: 'information-circle-outline',
      modal: {
        title: 'SmartParking Info',
        message:
          'SmartParking connects drivers with verified parking buildings, transparent VND fee calculators, and instant map navigation.',
        icon: 'information-circle-outline',
      },
    },
  ];

  return (
    <SafeAreaView
      edges={['top', 'left', 'right']}
      style={[styles.safe, { backgroundColor: colors.canvas }]}
    >
      <ScrollView
        contentContainerStyle={styles.scrollContent}
        showsVerticalScrollIndicator={false}
      >
        {/* Top Brand Header */}
        <View style={styles.topHeader}>
          <View style={styles.brandGroup}>
            <View style={[styles.brandBadge, { backgroundColor: colors.primary }]}>
              <Text style={[styles.brandLetter, { color: colors.onPrimary }]}>P</Text>
            </View>
            <View>
              <Text style={[styles.brandTitle, { color: colors.ink }]}>SmartParking</Text>
              <Text style={[styles.brandCaption, { color: colors.muted }]}>
                Mobile Companion
              </Text>
            </View>
          </View>

          <Pressable
            onPress={() => navigation.navigate('Profile')}
            accessibilityRole="button"
            accessibilityLabel="Open profile"
            style={({ pressed }) => [
              styles.userPill,
              {
                backgroundColor: colors.surface,
                borderColor: colors.line,
                opacity: pressed ? 0.85 : 1,
              },
            ]}
          >
            <View style={[styles.userDot, { backgroundColor: colors.primary }]}>
              <Text style={[styles.userDotText, { color: colors.onPrimary }]}>
                {firstName.charAt(0).toUpperCase()}
              </Text>
            </View>
            <Text style={[styles.userPillName, { color: colors.ink }]} numberOfLines={1}>
              {firstName}
            </Text>
            <Ionicons name="chevron-forward" size={14} color={colors.muted} />
          </Pressable>
        </View>

        {/* Non-blocking Owner Setup Banner */}
        {accountType === 'PARKING_OWNER' && !profileCompleted ? (
          <View
            style={[
              styles.setupBanner,
              {
                backgroundColor: colors.warningSoft,
                borderColor: colors.warning,
              },
            ]}
          >
            <Ionicons name="warning-outline" size={18} color={colors.warning} />
            <Text style={[styles.setupBannerText, { color: colors.ink }]}>
              Owner profile setup is incomplete. Complete business details on the web portal to
              publish new parking plots.
            </Text>
          </View>
        ) : null}

        {/* Hero Welcome Card */}
        <View
          style={[
            styles.heroCard,
            getCardShadow(isDark),
            { backgroundColor: colors.heroBg },
          ]}
        >
          <View style={styles.heroTopRow}>
            <View style={[styles.statusPill, { backgroundColor: colors.primarySoft }]}>
              <View style={[styles.liveDot, { backgroundColor: colors.primaryDark }]} />
              <Text style={[styles.statusPillText, { color: colors.primaryDark }]}>
                Live Map Ready
              </Text>
            </View>
            <Text style={[styles.roleTag, { color: colors.heroMuted }]}>
              {formatRoleLabel(accountType)}
            </Text>
          </View>

          <Text style={[styles.heroHeadline, { color: colors.heroInk }]}>
            Find &amp; Navigate to Smart Parking
          </Text>
          <Text style={[styles.heroSub, { color: colors.heroMuted }]}>
            Browse live parking plots, compare hourly &amp; daily VND rates, and launch
            turn-by-turn directions in one tap.
          </Text>

          <Pressable
            onPress={() => navigation.navigate('ParkingMap')}
            style={({ pressed }) => [
              styles.heroCta,
              {
                backgroundColor: pressed ? colors.primaryDark : colors.primary,
              },
            ]}
          >
            <Ionicons name="navigate-outline" size={17} color={colors.onPrimary} />
            <Text style={[styles.heroCtaText, { color: colors.onPrimary }]}>
              Open Live Parking Map
            </Text>
          </Pressable>
        </View>

        {/* Section Title */}
        <View style={styles.sectionHeader}>
          <Text style={[styles.sectionTitle, { color: colors.ink }]}>Quick Actions</Text>
          <Text style={[styles.sectionHint, { color: colors.muted }]}>
            Tap a tile to get started
          </Text>
        </View>

        {/* 2x2 Action Grid */}
        <View style={styles.grid}>
          {/* 1. View Parking Map (Functional - Highlighted Primary Card) */}
          <Pressable
            onPress={() => navigation.navigate('ParkingMap')}
            accessibilityRole="button"
            style={({ pressed }) => [
              styles.gridCard,
              getCardShadow(isDark),
              {
                backgroundColor: colors.surface,
                borderColor: colors.primary,
                borderWidth: 1.5,
                opacity: pressed ? 0.92 : 1,
              },
            ]}
          >
            <View style={styles.gridCardTop}>
              <View style={[styles.gridIconBox, { backgroundColor: colors.primarySoft }]}>
                <Ionicons name="map-outline" size={24} color={colors.link} />
              </View>
              <View style={[styles.liveBadge, { backgroundColor: colors.primarySoft }]}>
                <Text style={[styles.liveBadgeText, { color: colors.link }]}>Live</Text>
              </View>
            </View>
            <Text style={[styles.gridTitle, { color: colors.ink }]}>View Parking Map</Text>
            <Text style={[styles.gridSub, { color: colors.muted }]}>
              Explore plots, fees &amp; directions
            </Text>
          </Pressable>

          {/* 2, 3, 4. Placeholder Cards */}
          {placeholderActions.map((item) => (
            <Pressable
              key={item.id}
              onPress={() => setSoonPayload(item.modal)}
              accessibilityRole="button"
              style={({ pressed }) => [
                styles.gridCard,
                getCardShadow(isDark),
                {
                  backgroundColor: colors.surface,
                  borderColor: colors.line,
                  borderWidth: 1,
                  opacity: pressed ? 0.88 : 1,
                },
              ]}
            >
              <View style={styles.gridCardTop}>
                <View style={[styles.gridIconBox, { backgroundColor: colors.surfaceSoft }]}>
                  <Ionicons name={item.icon} size={23} color={colors.muted} />
                </View>
                <View style={[styles.soonBadge, { backgroundColor: colors.surfaceSoft }]}>
                  <Text style={[styles.soonBadgeText, { color: colors.muted }]}>Soon</Text>
                </View>
              </View>
              <Text style={[styles.gridTitle, { color: colors.ink }]}>{item.title}</Text>
              <Text style={[styles.gridSub, { color: colors.muted }]}>{item.subtitle}</Text>
            </Pressable>
          ))}
        </View>
      </ScrollView>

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
  scrollContent: {
    padding: SPACING.xl,
    paddingBottom: SPACING.xxl + 12,
    gap: SPACING.lg,
  },
  topHeader: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: SPACING.md,
  },
  brandGroup: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: SPACING.sm + 2,
  },
  brandBadge: {
    width: 40,
    height: 40,
    borderRadius: RADII.sm,
    alignItems: 'center',
    justifyContent: 'center',
  },
  brandLetter: {
    fontFamily: FONTS.bold,
    fontSize: 20,
  },
  brandTitle: {
    fontFamily: FONTS.bold,
    fontSize: 18,
    letterSpacing: -0.3,
  },
  brandCaption: {
    fontFamily: FONTS.regular,
    fontSize: 11.5,
  },
  userPill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    borderWidth: 1,
    borderRadius: RADII.pill,
    paddingVertical: 5,
    paddingLeft: 5,
    paddingRight: 10,
    maxWidth: 150,
  },
  userDot: {
    width: 26,
    height: 26,
    borderRadius: RADII.pill,
    alignItems: 'center',
    justifyContent: 'center',
  },
  userDotText: {
    fontFamily: FONTS.bold,
    fontSize: 12,
  },
  userPillName: {
    fontFamily: FONTS.semibold,
    fontSize: 13,
    flexShrink: 1,
  },
  setupBanner: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    gap: SPACING.sm,
    borderWidth: 1,
    borderRadius: RADII.md,
    padding: SPACING.md,
  },
  setupBannerText: {
    flex: 1,
    fontFamily: FONTS.medium,
    fontSize: 12.5,
    lineHeight: 18,
  },
  heroCard: {
    borderRadius: RADII.lg,
    padding: SPACING.xl,
  },
  heroTopRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: SPACING.md,
  },
  statusPill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    paddingHorizontal: SPACING.md,
    paddingVertical: 5,
    borderRadius: RADII.pill,
  },
  liveDot: {
    width: 7,
    height: 7,
    borderRadius: 4,
  },
  statusPillText: {
    fontFamily: FONTS.semibold,
    fontSize: 11.5,
  },
  roleTag: {
    fontFamily: FONTS.medium,
    fontSize: 12,
  },
  heroHeadline: {
    fontFamily: FONTS.bold,
    fontSize: 23,
    lineHeight: 29,
    letterSpacing: -0.4,
    marginBottom: SPACING.sm,
  },
  heroSub: {
    fontFamily: FONTS.regular,
    fontSize: 13.5,
    lineHeight: 20,
    marginBottom: SPACING.lg,
  },
  heroCta: {
    height: 44,
    borderRadius: RADII.sm,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: SPACING.sm,
  },
  heroCtaText: {
    fontFamily: FONTS.bold,
    fontSize: 14,
  },
  sectionHeader: {
    flexDirection: 'row',
    alignItems: 'baseline',
    justifyContent: 'space-between',
    marginTop: SPACING.xs,
  },
  sectionTitle: {
    fontFamily: FONTS.bold,
    fontSize: 17,
  },
  sectionHint: {
    fontFamily: FONTS.regular,
    fontSize: 12,
  },
  grid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    gap: SPACING.md,
  },
  gridCard: {
    width: '48%',
    flexGrow: 1,
    minWidth: 148,
    borderRadius: RADII.md,
    padding: SPACING.lg,
    gap: SPACING.xs + 2,
  },
  gridCardTop: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: SPACING.sm,
  },
  gridIconBox: {
    width: 44,
    height: 44,
    borderRadius: RADII.sm,
    alignItems: 'center',
    justifyContent: 'center',
  },
  liveBadge: {
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: RADII.pill,
  },
  liveBadgeText: {
    fontFamily: FONTS.bold,
    fontSize: 11,
  },
  soonBadge: {
    paddingHorizontal: 8,
    paddingVertical: 3,
    borderRadius: RADII.pill,
  },
  soonBadgeText: {
    fontFamily: FONTS.semibold,
    fontSize: 11,
  },
  gridTitle: {
    fontFamily: FONTS.bold,
    fontSize: 15,
  },
  gridSub: {
    fontFamily: FONTS.regular,
    fontSize: 12,
    lineHeight: 16,
  },
});
