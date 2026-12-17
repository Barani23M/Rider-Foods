import { Link } from 'expo-router';
import { ScrollView, StyleSheet, Text, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

const colors = {
  ink: '#18211d',
  muted: '#69746e',
  green: '#176b4a',
  lime: '#d9f36a',
  line: '#e6e9e3',
};

export default function WelcomeScreen() {
  return (
    <SafeAreaView style={styles.safeArea}>
      <ScrollView contentContainerStyle={styles.content}>
        <View style={styles.topBar}>
          <View style={styles.brandMark}><Text style={styles.brandGlyph}>r</Text></View>
          <Text style={styles.brandName}>rider foods</Text>
          <Text style={styles.topLabel}>YOUR EVERYDAY, DELIVERED</Text>
        </View>

        <View style={styles.hero}>
          <View style={styles.eyebrow}>
            <View style={styles.liveDot} />
            <Text style={styles.eyebrowText}>MADE FOR YOUR ROUTINE</Text>
          </View>
          <Text style={styles.headline}>Good things{'\n'}are on the{'\n'}way.</Text>
          <Text style={styles.heroCopy}>
            One thoughtful place to order what you love, or earn on the road.
          </Text>
          <View style={styles.routeCard}>
            <View style={styles.routeLine}>
              <View style={styles.routeDot} />
              <View style={styles.routeDash} />
              <View style={[styles.routeDot, styles.routeDotEnd]} />
            </View>
            <View style={styles.routeLabels}>
              <Text style={styles.routeLabel}>Your neighborhood</Text>
              <Text style={styles.routeLabel}>Your doorstep</Text>
            </View>
          </View>
        </View>

        <View style={styles.actions}>
          <Text style={styles.sectionTitle}>How will you use Rider Foods?</Text>
          <Link href="/register/customer" asChild>
            <Text style={styles.customerButton}>I want delicious food <Text style={styles.arrow}>↗</Text></Text>
          </Link>
          <Link href="/register/rider" asChild>
            <View style={styles.riderButton}>
              <View style={styles.riderIcon}><Text style={styles.riderIconText}>↗</Text></View>
              <View style={styles.riderTextWrap}>
                <Text style={styles.riderButtonTitle}>I want to ride</Text>
                <Text style={styles.riderButtonCaption}>Earn with every delivery</Text>
              </View>
              <Text style={styles.riderChevron}>›</Text>
            </View>
          </Link>
          <View style={styles.signInRow}>
            <Text style={styles.signInPrompt}>Already have an account?</Text>
            <Link href="/login/customer" style={styles.signInLink}>Customer sign in</Link>
            <Text style={styles.signInSeparator}>·</Text>
            <Link href="/login/rider" style={styles.signInLink}>Rider sign in</Link>
          </View>
          <Text style={styles.terms}>
            By continuing, you agree to our <Text style={styles.termsStrong}>Terms</Text> and{' '}
            <Text style={styles.termsStrong}>Privacy Policy</Text>.
          </Text>
        </View>
      </ScrollView>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safeArea: { flex: 1, backgroundColor: '#f6f7f4' },
  content: { flexGrow: 1, paddingHorizontal: 24, paddingBottom: 24, maxWidth: 560, width: '100%', alignSelf: 'center' },
  topBar: { minHeight: 72, flexDirection: 'row', alignItems: 'center' },
  brandMark: { width: 34, height: 34, borderRadius: 12, backgroundColor: colors.green, alignItems: 'center', justifyContent: 'center' },
  brandGlyph: { color: '#fff', fontSize: 24, fontWeight: '800', marginTop: -3 },
  brandName: { color: colors.ink, fontSize: 17, fontWeight: '800', marginLeft: 9, letterSpacing: -0.5 },
  topLabel: { color: colors.muted, fontSize: 8, fontWeight: '700', letterSpacing: 1, marginLeft: 'auto' },
  hero: { backgroundColor: colors.green, borderRadius: 30, padding: 26, minHeight: 375, overflow: 'hidden', justifyContent: 'center' },
  eyebrow: { alignSelf: 'flex-start', flexDirection: 'row', alignItems: 'center', backgroundColor: 'rgba(255,255,255,0.12)', paddingVertical: 8, paddingHorizontal: 11, borderRadius: 20 },
  liveDot: { width: 6, height: 6, borderRadius: 3, backgroundColor: colors.lime, marginRight: 7 },
  eyebrowText: { color: '#e4f2dc', fontSize: 9, fontWeight: '800', letterSpacing: 1.15 },
  headline: { color: '#fff', fontSize: 54, fontWeight: '800', lineHeight: 56, letterSpacing: -2.6, marginTop: 22 },
  heroCopy: { color: '#d7e6dc', fontSize: 14, lineHeight: 21, maxWidth: 250, marginTop: 13 },
  routeCard: { position: 'absolute', right: -5, bottom: 23, width: 145, height: 95, backgroundColor: '#e7f2dc', borderRadius: 18, padding: 15, transform: [{ rotate: '-5deg' }] },
  routeLine: { flexDirection: 'row', alignItems: 'center', marginTop: 10 },
  routeDot: { width: 9, height: 9, borderRadius: 5, borderWidth: 2, borderColor: colors.green, backgroundColor: '#fff' },
  routeDotEnd: { backgroundColor: colors.lime, borderColor: colors.green },
  routeDash: { flex: 1, height: 1, borderStyle: 'dashed', borderTopWidth: 1, borderColor: colors.green },
  routeLabels: { flexDirection: 'row', justifyContent: 'space-between', marginTop: 11 },
  routeLabel: { color: colors.green, fontSize: 7, fontWeight: '700' },
  actions: { paddingTop: 25 },
  sectionTitle: { color: colors.ink, fontSize: 16, fontWeight: '800', marginBottom: 14 },
  customerButton: { backgroundColor: colors.lime, color: colors.ink, overflow: 'hidden', borderRadius: 18, padding: 19, fontSize: 15, fontWeight: '800', textAlign: 'center' },
  arrow: { fontSize: 17 },
  riderButton: { borderWidth: 1, borderColor: colors.line, backgroundColor: '#fff', borderRadius: 18, padding: 14, marginTop: 10, flexDirection: 'row', alignItems: 'center' },
  riderIcon: { width: 42, height: 42, borderRadius: 14, backgroundColor: '#edf4eb', alignItems: 'center', justifyContent: 'center' },
  riderIconText: { color: colors.green, fontSize: 21, fontWeight: '700' },
  riderTextWrap: { flex: 1, marginLeft: 12 },
  riderButtonTitle: { color: colors.ink, fontWeight: '800', fontSize: 14 },
  riderButtonCaption: { color: colors.muted, fontSize: 11, marginTop: 3 },
  riderChevron: { color: colors.green, fontSize: 25, paddingHorizontal: 4 },
  signInRow: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'center', alignItems: 'center', marginTop: 19 },
  signInPrompt: { color: colors.muted, fontSize: 11, marginRight: 7 },
  signInLink: { color: colors.green, fontSize: 11, fontWeight: '800', paddingVertical: 5 },
  signInSeparator: { color: colors.muted, fontSize: 12, marginHorizontal: 7 },
  terms: { color: colors.muted, fontSize: 10, textAlign: 'center', lineHeight: 16, marginTop: 19 },
  termsStrong: { color: colors.ink, fontWeight: '700' },
});
