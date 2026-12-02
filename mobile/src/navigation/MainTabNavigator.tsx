import React, { useState } from 'react';
import { createBottomTabNavigator } from '@react-navigation/bottom-tabs';
import { ComingSoonModal, type ComingSoonPayload } from '../components/ComingSoonModal';
import { MainHomeScreen } from '../screens/main/MainHomeScreen';
import { ProfileScreen } from '../screens/profile/ProfileScreen';
import { CustomBottomBar, type PlaceholderTabRoute } from './CustomBottomBar';
import type { MainTabParamList } from './types';

const Tab = createBottomTabNavigator<MainTabParamList>();

const PLACEHOLDER_COPY: Record<PlaceholderTabRoute, ComingSoonPayload> = {
  Favorites: {
    title: 'Saved Favorites',
    message:
      'Bookmark your preferred parking garages and commuter spots for one-tap navigation in an upcoming release.',
    icon: 'heart-outline',
  },
  QRScanner: {
    title: 'QR Entry & Exit Scanner',
    message:
      'Scan barrier VietQR and gate passes directly from your phone for contactless check-in and checkout.',
    icon: 'qr-code-outline',
  },
  Activity: {
    title: 'Parking Activity History',
    message:
      'View active parking sessions, digital receipts, and past fee breakdowns right here soon.',
    icon: 'time-outline',
  },
};

function PlaceholderScreen() {
  return null;
}

export function MainTabNavigator() {
  const [soonPayload, setSoonPayload] = useState<ComingSoonPayload | null>(null);

  const openPlaceholder = (route: PlaceholderTabRoute) => {
    setSoonPayload(PLACEHOLDER_COPY[route]);
  };

  return (
    <>
      <Tab.Navigator
        initialRouteName="Main"
        screenOptions={{
          headerShown: false,
        }}
        tabBar={(props) => (
          <CustomBottomBar {...props} onPlaceholderPress={openPlaceholder} />
        )}
      >
        <Tab.Screen name="Main" component={MainHomeScreen} />
        <Tab.Screen
          name="Favorites"
          component={PlaceholderScreen}
          listeners={{
            tabPress: (e) => {
              e.preventDefault();
              openPlaceholder('Favorites');
            },
          }}
        />
        <Tab.Screen
          name="QRScanner"
          component={PlaceholderScreen}
          listeners={{
            tabPress: (e) => {
              e.preventDefault();
              openPlaceholder('QRScanner');
            },
          }}
        />
        <Tab.Screen
          name="Activity"
          component={PlaceholderScreen}
          listeners={{
            tabPress: (e) => {
              e.preventDefault();
              openPlaceholder('Activity');
            },
          }}
        />
        <Tab.Screen name="Profile" component={ProfileScreen} />
      </Tab.Navigator>

      <ComingSoonModal
        visible={Boolean(soonPayload)}
        payload={soonPayload}
        onClose={() => setSoonPayload(null)}
      />
    </>
  );
}
