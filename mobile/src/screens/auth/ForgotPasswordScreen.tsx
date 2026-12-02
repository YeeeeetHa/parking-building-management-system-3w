import React, { useState } from 'react';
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
import type { AuthStackParamList } from '../../navigation/types';
import { useTheme } from '../../theme/ThemeContext';
import { FONTS, RADII, SPACING, getCardShadow } from '../../theme/tokens';

type Props = NativeStackScreenProps<AuthStackParamList, 'ForgotPassword'>;
type ResetStep = 1 | 2 | 3 | 4;

export function ForgotPasswordScreen({ navigation }: Props) {
  const { colors, isDark } = useTheme();

  const [step, setStep] = useState<ResetStep>(1);
  const [email, setEmail] = useState('');
  const [name, setName] = useState('');
  const [otp, setOtp] = useState('');
  const [resetToken, setResetToken] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState('');
  const [infoMsg, setInfoMsg] = useState('');

  const handleRequestOtp = async () => {
    setErrorMsg('');
    setInfoMsg('');
    const cleanEmail = email.trim().toLowerCase();
    if (!cleanEmail) {
      setErrorMsg('Email address is required.');
      return;
    }

    setLoading(true);
    try {
      const data = await apiRequest<{ email?: string }>(ENDPOINTS.auth.forgotPassword, {
        method: 'POST',
        skipAuth: true,
        body: {
          email: cleanEmail,
          name: name.trim() || undefined,
        },
      });
      setInfoMsg(`Verification code sent to ${data.email || cleanEmail}.`);
      setStep(2);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to send OTP.');
    } finally {
      setLoading(false);
    }
  };

  const handleVerifyOtp = async () => {
    setErrorMsg('');
    const cleanOtp = otp.trim();
    if (!/^\d{6}$/.test(cleanOtp)) {
      setErrorMsg('Please enter the 6-digit OTP sent to your email.');
      return;
    }

    setLoading(true);
    try {
      const data = await apiRequest<{ resetToken?: string; reset_token?: string }>(
        ENDPOINTS.auth.verifyOtp,
        {
          method: 'POST',
          skipAuth: true,
          body: {
            email: email.trim().toLowerCase(),
            otp: cleanOtp,
          },
        },
      );
      const token = data.resetToken || data.reset_token;
      if (!token) {
        throw new Error('Server did not return a reset token.');
      }
      setResetToken(token);
      setInfoMsg('OTP verified. Set your new password below.');
      setStep(3);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Invalid or expired OTP.');
    } finally {
      setLoading(false);
    }
  };

  const handleResetPassword = async () => {
    setErrorMsg('');
    if (newPassword.length < 6) {
      setErrorMsg('New password must be at least 6 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setErrorMsg('Passwords do not match.');
      return;
    }

    setLoading(true);
    try {
      await apiRequest(ENDPOINTS.auth.resetPassword, {
        method: 'POST',
        skipAuth: true,
        body: {
          email: email.trim().toLowerCase(),
          resetToken,
          newPassword,
          confirmPassword,
        },
      });
      setInfoMsg('Your password has been updated.');
      setStep(4);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Unable to reset password.');
    } finally {
      setLoading(false);
    }
  };

  const stepLabels = ['1. Email', '2. Verify OTP', '3. Password'];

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
              <View style={[styles.iconWrap, { backgroundColor: colors.primarySoft }]}>
                <Ionicons name="key-outline" size={24} color={colors.link} />
              </View>
              <Text style={[styles.title, { color: colors.ink }]}>Forgot Password</Text>
              <Text style={[styles.subtitle, { color: colors.muted }]}>
                Recover access to your SmartParking account in 3 steps
              </Text>
            </View>

            {step <= 3 ? (
              <View style={styles.stepRow}>
                {stepLabels.map((label, idx) => {
                  const active = step >= idx + 1;
                  return (
                    <View key={label} style={styles.stepItem}>
                      <View
                        style={[
                          styles.stepBar,
                          { backgroundColor: active ? colors.primary : colors.line },
                        ]}
                      />
                      <Text
                        style={[
                          styles.stepLabel,
                          { color: active ? colors.link : colors.muted },
                        ]}
                      >
                        {label}
                      </Text>
                    </View>
                  );
                })}
              </View>
            ) : null}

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

            {infoMsg && step !== 4 ? (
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

            {step === 1 ? (
              <>
                <SpInput
                  label="Account Email"
                  icon="mail-outline"
                  placeholder="you@example.com"
                  value={email}
                  onChangeText={setEmail}
                  keyboardType="email-address"
                  autoCapitalize="none"
                  autoCorrect={false}
                />
                <SpInput
                  label="Full Name (Optional)"
                  icon="person-outline"
                  placeholder="Account holder name"
                  value={name}
                  onChangeText={setName}
                />
                <SpButton
                  title="Send Verification Code"
                  icon="send-outline"
                  onPress={handleRequestOtp}
                  loading={loading}
                />
              </>
            ) : null}

            {step === 2 ? (
              <>
                <SpInput
                  label="6-Digit Email OTP"
                  icon="keypad-outline"
                  placeholder="123456"
                  value={otp}
                  onChangeText={(text) => setOtp(text.replace(/\D/g, '').slice(0, 6))}
                  keyboardType="number-pad"
                  maxLength={6}
                />
                <SpButton
                  title="Verify OTP"
                  icon="checkmark-done-outline"
                  onPress={handleVerifyOtp}
                  loading={loading}
                />
                <Pressable
                  onPress={() => {
                    setErrorMsg('');
                    setStep(1);
                  }}
                  style={styles.secondaryAction}
                >
                  <Text style={[styles.linkText, { color: colors.link }]}>
                    Change email or resend code
                  </Text>
                </Pressable>
              </>
            ) : null}

            {step === 3 ? (
              <>
                <SpInput
                  label="New Password"
                  icon="lock-closed-outline"
                  placeholder="Minimum 6 characters"
                  value={newPassword}
                  onChangeText={setNewPassword}
                  isPassword
                  autoCapitalize="none"
                />
                <SpInput
                  label="Confirm New Password"
                  icon="shield-checkmark-outline"
                  placeholder="Repeat new password"
                  value={confirmPassword}
                  onChangeText={setConfirmPassword}
                  isPassword
                  autoCapitalize="none"
                />
                <SpButton
                  title="Reset Password"
                  icon="refresh-outline"
                  onPress={handleResetPassword}
                  loading={loading}
                />
              </>
            ) : null}

            {step === 4 ? (
              <View style={styles.successWrap}>
                <View style={[styles.successBadge, { backgroundColor: colors.primarySoft }]}>
                  <Ionicons name="checkmark-circle" size={44} color={colors.success} />
                </View>
                <Text style={[styles.successTitle, { color: colors.ink }]}>
                  Password Reset Complete
                </Text>
                <Text style={[styles.successSub, { color: colors.muted }]}>
                  You can now sign in with your new password for {email.trim().toLowerCase()}.
                </Text>
                <SpButton
                  title="Back to Sign In"
                  icon="log-in-outline"
                  onPress={() =>
                    navigation.navigate('SignIn', {
                      prefilledEmail: email.trim().toLowerCase(),
                    })
                  }
                  style={styles.fullWidthBtn}
                />
              </View>
            ) : null}

            {step !== 4 ? (
              <Pressable
                onPress={() => navigation.navigate('SignIn', {})}
                style={styles.backLink}
                accessibilityRole="link"
              >
                <Ionicons name="arrow-back" size={16} color={colors.link} />
                <Text style={[styles.linkText, { color: colors.link }]}>Back to Sign In</Text>
              </Pressable>
            ) : null}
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
  headerWrap: {
    alignItems: 'center',
    marginBottom: SPACING.lg,
  },
  iconWrap: {
    width: 52,
    height: 52,
    borderRadius: RADII.pill,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: SPACING.md,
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
  stepRow: {
    flexDirection: 'row',
    gap: SPACING.sm,
    marginBottom: SPACING.xl,
  },
  stepItem: {
    flex: 1,
    gap: 5,
  },
  stepBar: {
    height: 4,
    borderRadius: RADII.pill,
  },
  stepLabel: {
    fontFamily: FONTS.semibold,
    fontSize: 11,
    textAlign: 'center',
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
  secondaryAction: {
    alignItems: 'center',
    marginTop: SPACING.md,
  },
  backLink: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    marginTop: SPACING.xl,
  },
  linkText: {
    fontFamily: FONTS.semibold,
    fontSize: 13.5,
  },
  successWrap: {
    alignItems: 'center',
    paddingVertical: SPACING.sm,
  },
  successBadge: {
    width: 72,
    height: 72,
    borderRadius: RADII.pill,
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: SPACING.md,
  },
  successTitle: {
    fontFamily: FONTS.bold,
    fontSize: 18,
    marginBottom: 6,
  },
  successSub: {
    fontFamily: FONTS.regular,
    fontSize: 13.5,
    textAlign: 'center',
    lineHeight: 20,
    marginBottom: SPACING.xl,
  },
  fullWidthBtn: {
    width: '100%',
  },
});
