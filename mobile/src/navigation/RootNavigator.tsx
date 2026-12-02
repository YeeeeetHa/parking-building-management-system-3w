import React from 'react';
import { ActivityIndicator, StyleSheet, Text, View } from 'react-native';
import { NavigationContainer } from '@react-navigation/native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { useAuth } from '../context/AuthContext';
import { ForgotPasswordScreen } from '../screens/auth/ForgotPasswordScreen';
import { SignInScreen } from '../screens/auth/SignInScreen';
import { SignUpScreen } from '../screens/auth/SignUpScreen';
import { ParkingMapScreen } from '../screens/main/ParkingMapScreen';
import { useTheme } from '../theme/ThemeContext';
import { FONTS, RADII, SPACING } from '../theme/tokens';
import { MainTabNavigator } from './MainTabNavigator';
import type { AppStackParamList, AuthStackParamList } from './types';

const AuthStack = createNativeStackNavigator<AuthStackParamList>();
const AppStack = createNativeStackNavigator<AppStackParamList>();

function SplashLoader() {
  const { colors } = useTheme();

  return (
    <View style={[styles.splash, { backgroundColor: colors.heroBg }]}>
      <View style={[styles.logoBox, { backgroundColor: colors.primary }]}>
        <Text style={[styles.logoLetter, { color: colors.onPrimary }]}>P</Text>
      </View>
      <Text style={[styles.brandTitle, { color: colors.heroInk }]}>SmartParking</Text>
      <Text style={[styles.brandSub, { color: colors.heroMuted }]}>
        Restoring your session…
      </Text>
      <ActivityIndicator size="large" color={colors.primary} style={styles.spinner} />
    </View>
  );
}

export function RootNavigator() {
  const { isHydrating, isAuthenticated } = useAuth();
  const { navigationTheme } = useTheme();

  if (isHydrating) {
    return <SplashLoader />;
  }

  return (
    <NavigationContainer theme={navigationTheme}>
      {isAuthenticated ? (
        <AppStack.Navigator screenOptions={{ headerShown: false }}>
          <AppStack.Screen name="MainTabs" component={MainTabNavigator} />
          <AppStack.Screen name="ParkingMap" component={ParkingMapScreen} />
        </AppStack.Navigator>
      ) : (
        <AuthStack.Navigator screenOptions={{ headerShown: false }}>
          <AuthStack.Screen name="SignIn" component={SignInScreen} />
          <AuthStack.Screen name="SignUp" component={SignUpScreen} />
          <AuthStack.Screen name="ForgotPassword" component={ForgotPasswordScreen} />
        </AuthStack.Navigator>
      )}
    </NavigationContainer>
  );
}

const styles = StyleSheet.create({
  splash: {
    flex: 1,
    alignItems: 'center',
    justifyContent: 'center',
    padding: SPACING.xxl,
  },
  logoBox: {
    width: 64,
    height: 64,
    borderRadius: RADII.md,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: SPACING.md,
  },
  logoLetter: {
    fontFamily: FONTS.bold,
    fontSize: 30,
  },
  brandTitle: {
    fontFamily: FONTS.bold,
    fontSize: 24,
  },
  brandSub: {
    fontFamily: FONTS.regular,
    fontSize: 13.5,
    marginTop: 4,
  },
  spinner: {
    marginTop: SPACING.xl,
  },
});
