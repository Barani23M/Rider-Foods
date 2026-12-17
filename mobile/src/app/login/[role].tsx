import { Link, useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import {
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  TextInput,
  View,
} from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { loginAccount, logoutAccount, type AccountRole, type RegistrationResult } from '../../lib/registration';

const palette = {
  ink: '#18211d',
  muted: '#69746e',
  green: '#176b4a',
  lime: '#d9f36a',
  line: '#e6e9e3',
  red: '#a1342b',
};

export default function LoginScreen() {
  const { role: roleParam } = useLocalSearchParams<{ role: string }>();
  const role: AccountRole = roleParam === 'rider' ? 'RIDER' : 'CUSTOMER';
  const isRider = role === 'RIDER';
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [account, setAccount] = useState<RegistrationResult | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  async function submitLogin() {
    setError('');
    if (!/^[6-9]\d{9}$/.test(phone)) {
      setError('Enter a valid 10-digit Indian mobile number.');
      return;
    }
    if (!password) {
      setError('Enter your password.');
      return;
    }

    setLoading(true);
    try {
      const signedInAccount = await loginAccount({ phone, password, role });
      setAccount(signedInAccount);
      setPassword('');
    } catch (loginError) {
      setError(loginError instanceof Error ? loginError.message : 'Sign in could not be completed. Please try again.');
    } finally {
      setLoading(false);
    }
  }

  async function signOut() {
    setError('');
    setLoading(true);
    try {
      await logoutAccount();
      setAccount(null);
    } catch (logoutError) {
      setError(logoutError instanceof Error ? logoutError.message : 'You could not be signed out. Please try again.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <SafeAreaView style={styles.safeArea}>
      <KeyboardAvoidingView style={styles.flex} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
          <Link href="/" asChild>
            <Pressable accessibilityRole="button" style={styles.backButton}>
              <Text style={styles.backArrow}>‹</Text>
              <Text style={styles.backText}>Back</Text>
            </Pressable>
          </Link>

          <View style={styles.brandRow}>
            <View style={styles.brandMark}><Text style={styles.brandGlyph}>r</Text></View>
            <Text style={styles.brandName}>rider foods</Text>
            <View style={styles.rolePill}>
              <Text style={styles.rolePillText}>{isRider ? 'RIDER PARTNER' : 'CUSTOMER'}</Text>
            </View>
          </View>

          {account ? (
            <View style={styles.card}>
              <View style={styles.successMark}><Text style={styles.successCheck}>✓</Text></View>
              <Text style={styles.eyebrow}>SIGNED IN</Text>
              <Text style={styles.title}>Welcome back, {account.name.split(/\s+/)[0]}.</Text>
              <Text style={styles.description}>
                Your account is saved. Phone and identity verification are still pending, so delivery services are not active yet.
              </Text>
              <View style={styles.statusRow}>
                <View style={styles.statusDot} />
                <Text style={styles.statusText}>PENDING VERIFICATION</Text>
              </View>
              {error ? <Text accessibilityRole="alert" style={styles.errorText}>{error}</Text> : null}
              <Pressable
                accessibilityRole="button"
                disabled={loading}
                onPress={signOut}
                style={({ pressed }) => [styles.secondaryButton, pressed && styles.pressed, loading && styles.disabled]}
              >
                {loading ? <ActivityIndicator color={palette.green} /> : <Text style={styles.secondaryButtonText}>Sign out</Text>}
              </Pressable>
            </View>
          ) : (
            <>
              <View style={styles.heading}>
                <Text style={styles.eyebrow}>WELCOME BACK</Text>
                <Text style={styles.title}>Sign in to your account.</Text>
                <Text style={styles.description}>
                  Use the mobile number and password you registered with.
                </Text>
              </View>

              <View style={styles.formCard}>
                <Text style={styles.label}>MOBILE NUMBER</Text>
                <View style={styles.phoneInput}>
                  <Text style={styles.countryCode}>+91</Text>
                  <View style={styles.phoneDivider} />
                  <TextInput
                    accessibilityLabel="Mobile number"
                    autoComplete="tel"
                    keyboardType="phone-pad"
                    maxLength={10}
                    placeholder="10-digit number"
                    placeholderTextColor="#9ba49e"
                    returnKeyType="next"
                    style={styles.phoneTextInput}
                    value={phone}
                    onChangeText={(value) => setPhone(value.replace(/\D/g, ''))}
                  />
                </View>

                <Text style={styles.passwordLabel}>PASSWORD</Text>
                <TextInput
                  accessibilityLabel="Password"
                  autoCapitalize="none"
                  autoComplete="current-password"
                  onChangeText={setPassword}
                  onSubmitEditing={submitLogin}
                  placeholder="Your password"
                  placeholderTextColor="#9ba49e"
                  returnKeyType="go"
                  secureTextEntry
                  style={styles.input}
                  textContentType="password"
                  value={password}
                />

                {error ? <Text accessibilityRole="alert" style={styles.errorText}>{error}</Text> : null}

                <Pressable
                  accessibilityRole="button"
                  disabled={loading}
                  onPress={submitLogin}
                  style={({ pressed }) => [styles.submitButton, pressed && styles.pressed, loading && styles.disabled]}
                >
                  {loading ? (
                    <ActivityIndicator color={palette.ink} />
                  ) : (
                    <Text style={styles.submitButtonText}>Sign in <Text style={styles.submitArrow}>↗</Text></Text>
                  )}
                </Pressable>
              </View>

              <Link href={isRider ? '/register/rider' : '/register/customer'} asChild>
                <Pressable style={styles.registerLink}>
                  <Text style={styles.registerText}>New to Rider Foods? <Text style={styles.registerEmphasis}>Create an account</Text></Text>
                </Pressable>
              </Link>
            </>
          )}

          <Text style={styles.footer}>A little closer to the good stuff.</Text>
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#f6f7f4' },
  flex: { flex: 1 },
  content: { flexGrow: 1, paddingHorizontal: 24, paddingBottom: 22, maxWidth: 560, width: '100%', alignSelf: 'center' },
  backButton: { minHeight: 48, flexDirection: 'row', alignItems: 'center', alignSelf: 'flex-start', paddingRight: 12 },
  backArrow: { color: palette.green, fontSize: 28, lineHeight: 30, marginRight: 5 },
  backText: { color: palette.muted, fontSize: 13, fontWeight: '600' },
  brandRow: { flexDirection: 'row', alignItems: 'center', marginTop: 12 },
  brandMark: { width: 34, height: 34, borderRadius: 12, backgroundColor: palette.green, alignItems: 'center', justifyContent: 'center' },
  brandGlyph: { color: '#fff', fontSize: 24, fontWeight: '800', marginTop: -3 },
  brandName: { color: palette.ink, fontSize: 17, fontWeight: '800', marginLeft: 9, letterSpacing: -0.5 },
  rolePill: { backgroundColor: '#e8efe7', borderRadius: 20, paddingHorizontal: 10, paddingVertical: 7, marginLeft: 'auto' },
  rolePillText: { color: palette.green, fontSize: 8, fontWeight: '800', letterSpacing: 0.9 },
  heading: { marginTop: 48, marginBottom: 26 },
  eyebrow: { color: palette.green, fontSize: 10, fontWeight: '800', letterSpacing: 1.4 },
  title: { color: palette.ink, fontSize: 35, fontWeight: '800', letterSpacing: -1.5, lineHeight: 40, marginTop: 11 },
  description: { color: palette.muted, fontSize: 14, lineHeight: 22, marginTop: 11, maxWidth: 380 },
  formCard: { backgroundColor: '#fff', borderRadius: 24, borderWidth: 1, borderColor: palette.line, padding: 21 },
  label: { color: palette.ink, fontSize: 10, fontWeight: '800', letterSpacing: 1 },
  input: { height: 54, borderWidth: 1, borderColor: palette.line, borderRadius: 14, marginTop: 9, paddingHorizontal: 15, color: palette.ink, fontSize: 14 },
  passwordLabel: { color: palette.ink, fontSize: 10, fontWeight: '800', letterSpacing: 1, marginTop: 21 },
  phoneInput: { height: 54, flexDirection: 'row', alignItems: 'center', borderWidth: 1, borderColor: palette.line, borderRadius: 14, marginTop: 9, paddingHorizontal: 15 },
  countryCode: { color: palette.ink, fontSize: 14, fontWeight: '700' },
  phoneDivider: { width: 1, height: 23, backgroundColor: palette.line, marginHorizontal: 12 },
  phoneTextInput: { flex: 1, height: '100%', color: palette.ink, fontSize: 14 },
  errorText: { color: palette.red, fontSize: 12, lineHeight: 18, marginTop: 15 },
  submitButton: { minHeight: 54, borderRadius: 15, backgroundColor: palette.lime, alignItems: 'center', justifyContent: 'center', marginTop: 22 },
  pressed: { opacity: 0.78 },
  disabled: { opacity: 0.65 },
  submitButtonText: { color: palette.ink, fontSize: 14, fontWeight: '800' },
  submitArrow: { fontSize: 17 },
  registerLink: { alignItems: 'center', paddingVertical: 22 },
  registerText: { color: palette.muted, fontSize: 12 },
  registerEmphasis: { color: palette.green, fontWeight: '800' },
  card: { alignItems: 'center', backgroundColor: '#fff', borderRadius: 24, borderWidth: 1, borderColor: palette.line, padding: 25, marginTop: 48 },
  successMark: { width: 60, height: 60, borderRadius: 22, backgroundColor: '#e8f4e7', alignItems: 'center', justifyContent: 'center', marginBottom: 23 },
  successCheck: { color: palette.green, fontSize: 32, fontWeight: '700' },
  statusRow: { flexDirection: 'row', alignItems: 'center', marginTop: 22, backgroundColor: '#f5f7ef', paddingVertical: 11, paddingHorizontal: 13, borderRadius: 20 },
  statusDot: { width: 7, height: 7, borderRadius: 4, backgroundColor: '#ca9b2b', marginRight: 8 },
  statusText: { color: palette.ink, fontSize: 9, fontWeight: '800', letterSpacing: 0.9 },
  secondaryButton: { borderWidth: 1, borderColor: palette.line, borderRadius: 15, minHeight: 50, alignItems: 'center', justifyContent: 'center', alignSelf: 'stretch', marginTop: 23 },
  secondaryButtonText: { color: palette.green, fontSize: 13, fontWeight: '800' },
  footer: { color: palette.muted, fontSize: 11, textAlign: 'center', marginTop: 'auto', paddingTop: 24 },
});
