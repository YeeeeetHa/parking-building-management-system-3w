import React, { useEffect, useState } from 'react';
import {
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { Ionicons } from '@expo/vector-icons';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { SpButton } from '../../components/SpButton';
import { SpInput } from '../../components/SpInput';
import { useAuth } from '../../context/AuthContext';
import type { AuthStackParamList } from '../../navigation/types';
import { useTheme } from '../../theme/ThemeContext';
import { FONTS, RADII, SPACING, getCardShadow } from '../../theme/tokens';

type Props = NativeStackScreenProps<AuthStackParamList, 'SignIn'>;

const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export function SignInScreen({ navigation, route }: Props) {
  const { colors, isDark } = useTheme();
  const { login } = useAuth();

  const [email, setEmail] = useState(route.params?.prefilledEmail ?? '');
  const [password, setPassword] = useState('');
  const [emailErr, setEmailErr] = useState('');
  const [passErr, setPassErr] = useState('');
  const [serverErr, setServerErr] = useState('');
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (route.params?.prefilledEmail) {
      setEmail(route.params.prefilledEmail);
    }
  }, [route.params?.prefilledEmail]);

  const validate = (): boolean => {
    let ok = true;
    const trimmed = email.trim().toLowerCase();
    setEmailErr('');
    setPassErr('');
    setServerErr('');

    if (!trimmed) {
      setEmailErr('Email address is required.');
      ok = false;
    } else if (!EMAIL_RE.test(trimmed)) {
      setEmailErr('Please enter a valid email address.');
      ok = false;
    }
    if (!password) {
      setPassErr('Password is required.');
      ok = false;
    }
    return ok;
  };

  const handleSubmit = async () => {
    if (!validate()) return;
    setSubmitting(true);
    try {
      await login(email.trim().toLowerCase(), password);
    } catch (err) {
      setServerErr(err instanceof Error ? err.message : 'Unable to sign in.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <SafeAreaView style={[styles.safe, { backgroundColor: colors.canvas }]}>
      <KeyboardAvoidingView
        style={styles.flex}
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      >
        <ScrollView
          contentContainerStyle={styles.scrollContent}
          keyboardShouldPersistTaps="handled"
          showsVerticalScrollIndicator={false}
        >
          <View
            style={[
              styles.card,
              getCardShadow(isDark),
              {
                backgroundColor: colors.surface,
                borderColor: colors.line,
              },
            ]}
          >
            <View style={styles.brandWrap}>
              <View style={[styles.logoBox, { backgroundColor: colors.primary }]}>
                <Text style={[styles.logoLetter, { color: colors.onPrimary }]}>P</Text>
              </View>
              <Text style={[styles.title, { color: colors.ink }]}>Sign In to SmartParking</Text>
              <Text style={[styles.subtitle, { color: colors.muted }]}>
                Customer, Parking Owner &amp; Staff Companion
              </Text>
            </View>

            {serverErr ? (
              <View
                style={[
                  styles.alertBox,
                  { backgroundColor: colors.dangerSoft, borderColor: colors.danger },
                ]}
              >
                <Ionicons name="alert-circle" size={18} color={colors.danger} />
                <Text style={[styles.alertText, { color: colors.danger }]}>{serverErr}</Text>
              </View>
            ) : null}

            <SpInput
              label="Email Address"
              icon="mail-outline"
              placeholder="you@example.com"
              value={email}
              onChangeText={(text) => {
                setEmail(text);
                if (emailErr) setEmailErr('');
                if (serverErr) setServerErr('');
              }}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              textContentType="emailAddress"
              error={emailErr}
            />

            <SpInput
              label="Password"
              icon="lock-closed-outline"
              placeholder="Enter your password"
              value={password}
              onChangeText={(text) => {
                setPassword(text);
                if (passErr) setPassErr('');
                if (serverErr) setServerErr('');
              }}
              isPassword
              autoCapitalize="none"
              textContentType="password"
              error={passErr}
            />

            <View style={styles.linkRow}>
              <Pressable
                onPress={() => navigation.navigate('SignUp')}
                hitSlop={8}
                accessibilityRole="link"
              >
                <Text style={[styles.linkText, { color: colors.link }]}>
                  Create Account / Sign Up
                </Text>
              </Pressable>

              <Pressable
                onPress={() => navigation.navigate('ForgotPassword')}
                hitSlop={8}
                accessibilityRole="link"
              >
                <Text style={[styles.linkText, { color: colors.link }]}>Forgot Password?</Text>
              </Pressable>
            </View>

            <SpButton
              title="Sign In"
              icon="log-in-outline"
              onPress={handleSubmit}
              loading={submitting}
            />

            <View style={[styles.footerDivider, { borderTopColor: colors.line }]}>
              <Text style={[styles.footerPrompt, { color: colors.muted }]}>
                New to SmartParking?
              </Text>
              <SpButton
                title="Create Account / Sign Up"
                variant="outline"
                onPress={() => navigation.navigate('SignUp')}
              />
            </View>
          </View>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: {
    flex: 1,
  },
  flex: {
    flex: 1,
  },
  scrollContent: {
    flexGrow: 1,
    justifyContent: 'center',
    padding: SPACING.xl,
  },
  card: {
    width: '100%',
    maxWidth: 440,
    alignSelf: 'center',
    borderRadius: RADII.lg,
    borderWidth: 1,
    padding: SPACING.xxl,
  },
  brandWrap: {
    alignItems: 'center',
    marginBottom: SPACING.xl,
  },
  logoBox: {
    width: 54,
    height: 54,
    borderRadius: RADII.sm,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: SPACING.md,
  },
  logoLetter: {
    fontFamily: FONTS.bold,
    fontSize: 24,
  },
  title: {
    fontFamily: FONTS.bold,
    fontSize: 22,
    textAlign: 'center',
  },
  subtitle: {
    fontFamily: FONTS.regular,
    fontSize: 13.5,
    textAlign: 'center',
    marginTop: 4,
  },
  alertBox: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: SPACING.sm,
    borderWidth: 1,
    borderRadius: RADII.sm,
    paddingHorizontal: SPACING.md,
    paddingVertical: SPACING.sm + 2,
    marginBottom: SPACING.lg,
  },
  alertText: {
    flex: 1,
    fontFamily: FONTS.medium,
    fontSize: 13,
    lineHeight: 18,
  },
  linkRow: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    marginBottom: SPACING.xl,
    gap: SPACING.sm,
  },
  linkText: {
    fontFamily: FONTS.semibold,
    fontSize: 13,
  },
  footerDivider: {
    marginTop: SPACING.xl,
    paddingTop: SPACING.lg,
    borderTopWidth: 1,
    gap: SPACING.md,
  },
  footerPrompt: {
    fontFamily: FONTS.regular,
    fontSize: 13,
    textAlign: 'center',
  },
});
