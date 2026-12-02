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
import { apiRequest } from '../../api/client';
import { ENDPOINTS } from '../../api/endpoints';
import { SpButton } from '../../components/SpButton';
import { SpInput } from '../../components/SpInput';
import { useAuth } from '../../context/AuthContext';
import type { AuthStackParamList } from '../../navigation/types';
import { useTheme } from '../../theme/ThemeContext';
import { FONTS, RADII, SPACING, getCardShadow } from '../../theme/tokens';

type Props = NativeStackScreenProps<AuthStackParamList, 'SignUp'>;
type RegAccountType = 'CUSTOMER' | 'PARKING_OWNER';

export function SignUpScreen({ navigation }: Props) {
  const { colors, isDark } = useTheme();
  const { register } = useAuth();

  const [accountType, setAccountType] = useState<RegAccountType>('CUSTOMER');
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [otp, setOtp] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');

  const [otpSent, setOtpSent] = useState(false);
  const [countdown, setCountdown] = useState(0);
  const [sendingOtp, setSendingOtp] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [infoMsg, setInfoMsg] = useState('');

  useEffect(() => {
    if (countdown <= 0) return;
    const timer = setTimeout(() => setCountdown((c) => c - 1), 1000);
    return () => clearTimeout(timer);
  }, [countdown]);

  const handleSendOtp = async () => {
    setErrorMsg('');
    setInfoMsg('');
    const cleanName = name.trim();
    const cleanEmail = email.trim().toLowerCase();

    if (!cleanName || !cleanEmail) {
      setErrorMsg('Please enter your full name and email address first.');
      return;
    }

    setSendingOtp(true);
    try {
      const data = await apiRequest<{ email?: string; message?: string }>(
        ENDPOINTS.auth.registerOtp,
        {
          method: 'POST',
          skipAuth: true,
          body: {
            name: cleanName,
            email: cleanEmail,
            accountType,
          },
        },
      );
      setOtpSent(true);
      setCountdown(60);
      setInfoMsg(`Verification code sent to ${data.email || cleanEmail}.`);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to send verification code.');
    } finally {
      setSendingOtp(false);
    }
  };

  const handleRegister = async () => {
    setErrorMsg('');
    setInfoMsg('');
    const cleanName = name.trim();
    const cleanEmail = email.trim().toLowerCase();
    const cleanOtp = otp.trim();

    if (!cleanName || !cleanEmail || !cleanOtp || !password || !confirmPassword) {
      setErrorMsg('Please complete all required fields including the 6-digit OTP.');
      return;
    }
    if (!/^\d{6}$/.test(cleanOtp)) {
      setErrorMsg('Please enter a valid 6-digit numeric OTP.');
      return;
    }
    if (password.length < 6) {
      setErrorMsg('Password must be at least 6 characters.');
      return;
    }
    if (password !== confirmPassword) {
      setErrorMsg('Password and confirmation do not match.');
      return;
    }

    setSubmitting(true);
    try {
      await register({
        name: cleanName,
        email: cleanEmail,
        password,
        confirmPassword,
        otp: cleanOtp,
        accountType,
      });
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Registration failed.');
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
            <View style={styles.headerWrap}>
              <View style={[styles.logoBox, { backgroundColor: colors.primary }]}>
                <Text style={[styles.logoLetter, { color: colors.onPrimary }]}>P</Text>
              </View>
              <Text style={[styles.title, { color: colors.ink }]}>
                Sign Up / Create Account
              </Text>
              <Text style={[styles.subtitle, { color: colors.muted }]}>
                Choose your role and verify via 6-digit email OTP
              </Text>
            </View>

            <View style={styles.roleRow}>
              <Pressable
                onPress={() => setAccountType('CUSTOMER')}
                accessibilityRole="radio"
                accessibilityState={{ selected: accountType === 'CUSTOMER' }}
                style={[
                  styles.roleCard,
                  {
                    backgroundColor:
                      accountType === 'CUSTOMER' ? colors.primarySoft : colors.surfaceSoft,
                    borderColor:
                      accountType === 'CUSTOMER' ? colors.primary : colors.line,
                  },
                ]}
              >
                <Ionicons
                  name="car-sport-outline"
                  size={20}
                  color={accountType === 'CUSTOMER' ? colors.link : colors.muted}
                />
                <Text style={[styles.roleTitle, { color: colors.ink }]}>Customer</Text>
                <Text style={[styles.roleSub, { color: colors.muted }]}>
                  Find &amp; navigate to parking
                </Text>
              </Pressable>

              <Pressable
                onPress={() => setAccountType('PARKING_OWNER')}
                accessibilityRole="radio"
                accessibilityState={{ selected: accountType === 'PARKING_OWNER' }}
                style={[
                  styles.roleCard,
                  {
                    backgroundColor:
                      accountType === 'PARKING_OWNER' ? colors.primarySoft : colors.surfaceSoft,
                    borderColor:
                      accountType === 'PARKING_OWNER' ? colors.primary : colors.line,
                  },
                ]}
              >
                <Ionicons
                  name="business-outline"
                  size={20}
                  color={accountType === 'PARKING_OWNER' ? colors.link : colors.muted}
                />
                <Text style={[styles.roleTitle, { color: colors.ink }]}>Parking Owner</Text>
                <Text style={[styles.roleSub, { color: colors.muted }]}>
                  List &amp; manage your plots
                </Text>
              </Pressable>
            </View>

            {errorMsg ? (
              <View
                style={[
                  styles.alertBox,
                  { backgroundColor: colors.dangerSoft, borderColor: colors.danger },
                ]}
              >
                <Ionicons name="alert-circle" size={18} color={colors.danger} />
                <Text style={[styles.alertText, { color: colors.danger }]}>{errorMsg}</Text>
              </View>
            ) : null}

            {infoMsg ? (
              <View
                style={[
                  styles.alertBox,
                  { backgroundColor: colors.successSoft, borderColor: colors.success },
                ]}
              >
                <Ionicons name="checkmark-circle" size={18} color={colors.success} />
                <Text style={[styles.alertText, { color: colors.success }]}>{infoMsg}</Text>
              </View>
            ) : null}

            <SpInput
              label="Full Name"
              icon="person-outline"
              placeholder="e.g. Nguyen Van An"
              value={name}
              onChangeText={setName}
            />

            <SpInput
              label="Email Address"
              icon="mail-outline"
              placeholder="you@example.com"
              value={email}
              onChangeText={setEmail}
              keyboardType="email-address"
              autoCapitalize="none"
              autoCorrect={false}
              rightSlot={
                <SpButton
                  title={
                    sendingOtp
                      ? 'Sending'
                      : countdown > 0
                        ? `${countdown}s`
                        : otpSent
                          ? 'Resend'
                          : 'Send OTP'
                  }
                  variant="outline"
                  compact
                  loading={sendingOtp}
                  disabled={sendingOtp || countdown > 0}
                  onPress={handleSendOtp}
                />
              }
            />

            <SpInput
              label="6-Digit Email OTP"
              icon="keypad-outline"
              placeholder="123456"
              value={otp}
              onChangeText={(text) => setOtp(text.replace(/\D/g, '').slice(0, 6))}
              keyboardType="number-pad"
              maxLength={6}
            />

            <SpInput
              label="Password"
              icon="lock-closed-outline"
              placeholder="Minimum 6 characters"
              value={password}
              onChangeText={setPassword}
              isPassword
              autoCapitalize="none"
            />

            <SpInput
              label="Confirm Password"
              icon="shield-checkmark-outline"
              placeholder="Repeat password"
              value={confirmPassword}
              onChangeText={setConfirmPassword}
              isPassword
              autoCapitalize="none"
            />

            <SpButton
              title="Create Account"
              icon="person-add-outline"
              onPress={handleRegister}
              loading={submitting}
            />

            <Pressable
              onPress={() => navigation.navigate('SignIn')}
              style={styles.backLink}
              accessibilityRole="link"
            >
              <Ionicons name="arrow-back" size={16} color={colors.link} />
              <Text style={[styles.backLinkText, { color: colors.link }]}>
                Already have an account? Sign In
              </Text>
            </Pressable>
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
    maxWidth: 460,
    alignSelf: 'center',
    borderRadius: RADII.lg,
    borderWidth: 1,
    padding: SPACING.xxl,
  },
  headerWrap: {
    alignItems: 'center',
    marginBottom: SPACING.lg,
  },
  logoBox: {
    width: 48,
    height: 48,
    borderRadius: RADII.sm,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: SPACING.sm + 2,
  },
  logoLetter: {
    fontFamily: FONTS.bold,
    fontSize: 22,
  },
  title: {
    fontFamily: FONTS.bold,
    fontSize: 21,
    textAlign: 'center',
  },
  subtitle: {
    fontFamily: FONTS.regular,
    fontSize: 13,
    textAlign: 'center',
    marginTop: 4,
  },
  roleRow: {
    flexDirection: 'row',
    gap: SPACING.md,
    marginBottom: SPACING.lg,
  },
  roleCard: {
    flex: 1,
    borderWidth: 1.5,
    borderRadius: RADII.md,
    padding: SPACING.md,
    gap: 4,
  },
  roleTitle: {
    fontFamily: FONTS.bold,
    fontSize: 14,
    marginTop: 2,
  },
  roleSub: {
    fontFamily: FONTS.regular,
    fontSize: 11.5,
    lineHeight: 15,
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
  backLink: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    marginTop: SPACING.xl,
  },
  backLinkText: {
    fontFamily: FONTS.semibold,
    fontSize: 13.5,
  },
});
