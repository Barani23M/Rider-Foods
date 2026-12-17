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

import { registerAccount, type AccountRole } from '../../lib/registration';

const palette = {
  ink: '#18211d',
  muted: '#69746e',
  green: '#176b4a',
  lime: '#d9f36a',
  line: '#e6e9e3',
  red: '#a1342b',
};

export default function RegisterScreen() {
  const { role: roleParam } = useLocalSearchParams<{ role: string }>();
  const role: AccountRole = roleParam === 'rider' ? 'RIDER' : 'CUSTOMER';
  const isRider = role === 'RIDER';
  const [name, setName] = useState('');
  const [phone, setPhone] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [registered, setRegistered] = useState(false);

  async function submitRegistration() {
    setError('');
    if (name.trim().length < 2) {
      setError('Please enter your full name.');
      return;
    }
    if (!/^[6-9]\d{9}$/.test(phone)) {
      setError('Enter a valid 10-digit Indian mobile number.');
      return;
    }
    if (password.length < 10) {
      setError('Choose a password with at least 10 characters.');
      return;
    }

    setLoading(true);
    try {
      await registerAccount({ name: name.trim(), phone, password, role });
      setRegistered(true);
    } catch (registrationError) {
      setError(registrationError instanceof Error ? registrationError.message : 'Registration could not be completed.');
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

          {registered ? (
            <View style={styles.successCard}>
              <View style={styles.successMark}><Text style={styles.successCheck}>✓</Text></View>
              <Text style={styles.eyebrow}>YOU’RE IN THE RIGHT PLACE</Text>
              <Text style={styles.title}>Thanks, {name.trim().split(/\s+/)[0]}.</Text>
              <Text style={styles.description}>
                Your account has been saved. Phone verification is pending until an approved SMS provider is connected.
              </Text>
              <View style={styles.statusRow}>
                <View style={styles.statusDot} />
                <Text style={styles.statusText}>PENDING VERIFICATION</Text>
              </View>
              <Link href="/" asChild>
                <Pressable style={styles.secondaryButton}>
                  <Text style={styles.secondaryButtonText}>Back to home</Text>
                </Pressable>
              </Link>
            </View>
          ) : (
            <>
              <View style={styles.heading}>
                <Text style={styles.eyebrow}>A FRESH START</Text>
                <Text style={styles.title}>{isRider ? 'Let’s get you riding.' : 'Let’s get started.'}</Text>
                <Text style={styles.description}>
                  {isRider
                    ? 'Create your partner profile and take the first step towards earning on your schedule.'
                    : 'Create your account and get the good stuff, delivered to your door.'}
                </Text>
              </View>

              <View style={styles.formCard}>
                <Text style={styles.label}>FULL NAME</Text>
                <TextInput
                  accessibilityLabel="Full name"
                  autoCapitalize="words"
                  autoComplete="name"
                  placeholder="e.g. Ananya Kumar"
                  placeholderTextColor="#9ba49e"
                  returnKeyType="next"
                  style={styles.input}
                  value={name}
                  onChangeText={setName}
                />

                <Text style={[styles.label, styles.phoneLabel]}>MOBILE NUMBER</Text>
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
                    returnKeyType="done"
                    style={styles.phoneTextInput}
                    value={phone}
                    onChangeText={(value) => setPhone(value.replace(/\D/g, ''))}
                  />
                </View>
                <Text style={styles.helper}>We’ll use this number for account verification.</Text>

                <Text style={[styles.label, styles.passwordLabel]}>PASSWORD</Text>
                <TextInput
                  accessibilityLabel="Password"
                  autoCapitalize="none"
                  autoComplete="new-password"
                  placeholder="At least 10 characters"
                  placeholderTextColor="#9ba49e"
                  secureTextEntry
                  style={styles.input}
                  textContentType="newPassword"
                  value={password}
                  onChangeText={setPassword}
                />

                {error ? <Text accessibilityRole="alert" style={styles.errorText}>{error}</Text> : null}

                <Pressable
                  accessibilityRole="button"
                  disabled={loading}
                  onPress={submitRegistration}
                  style={({ pressed }) => [styles.submitButton, pressed && styles.pressed, loading && styles.disabled]}
                >
                  {loading ? (
                    <ActivityIndicator color={palette.ink} />
                  ) : (
                    <Text style={styles.submitButtonText}>Create my account <Text style={styles.submitArrow}>↗</Text></Text>
                  )}
                </Pressable>
                <Text style={styles.privacy}>
                  Passwords are protected before storage. Phone and identity verification are not enabled yet.
                </Text>
                <Link href={isRider ? '/login/rider' : '/login/customer'} style={styles.signInLink}>
                  Already have an account? Sign in
                </Link>
              </View>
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
  phoneLabel: { marginTop: 21 },
  passwordLabel: { marginTop: 20 },
  phoneInput: { height: 54, flexDirection: 'row', alignItems: 'center', borderWidth: 1, borderColor: palette.line, borderRadius: 14, marginTop: 9, paddingHorizontal: 15 },
  countryCode: { color: palette.ink, fontSize: 14, fontWeight: '700' },
  phoneDivider: { width: 1, height: 23, backgroundColor: palette.line, marginHorizontal: 12 },
  phoneTextInput: { flex: 1, height: '100%', color: palette.ink, fontSize: 14 },
  helper: { color: palette.muted, fontSize: 11, marginTop: 8 },
  errorText: { color: palette.red, fontSize: 12, lineHeight: 18, marginTop: 15 },
  submitButton: { minHeight: 54, borderRadius: 15, backgroundColor: palette.lime, alignItems: 'center', justifyContent: 'center', marginTop: 22 },
  pressed: { opacity: 0.78 },
  disabled: { opacity: 0.65 },
  submitButtonText: { color: palette.ink, fontSize: 14, fontWeight: '800' },
  submitArrow: { fontSize: 17 },
  privacy: { color: palette.muted, fontSize: 10, lineHeight: 16, textAlign: 'center', marginTop: 15 },
  signInLink: { color: palette.green, fontSize: 12, fontWeight: '800', textAlign: 'center', marginTop: 17 },
  successCard: { alignItems: 'center', backgroundColor: '#fff', borderRadius: 24, borderWidth: 1, borderColor: palette.line, padding: 25, marginTop: 48 },
  successMark: { width: 60, height: 60, borderRadius: 22, backgroundColor: '#e8f4e7', alignItems: 'center', justifyContent: 'center', marginBottom: 23 },
  successCheck: { color: palette.green, fontSize: 32, fontWeight: '700' },
  statusRow: { flexDirection: 'row', alignItems: 'center', marginTop: 22, backgroundColor: '#f5f7ef', paddingVertical: 11, paddingHorizontal: 13, borderRadius: 20 },
  statusDot: { width: 7, height: 7, borderRadius: 4, backgroundColor: '#ca9b2b', marginRight: 8 },
  statusText: { color: palette.ink, fontSize: 9, fontWeight: '800', letterSpacing: 0.9 },
  secondaryButton: { borderWidth: 1, borderColor: palette.line, borderRadius: 15, minHeight: 50, alignItems: 'center', justifyContent: 'center', alignSelf: 'stretch', marginTop: 23 },
  secondaryButtonText: { color: palette.green, fontSize: 13, fontWeight: '800' },
  footer: { color: palette.muted, fontSize: 11, textAlign: 'center', marginTop: 'auto', paddingTop: 24 },
});
