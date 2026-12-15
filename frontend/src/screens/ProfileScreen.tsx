import type { RiderProfile } from "../types";

type Props = {
  profile: RiderProfile;
  alertsEnabled: boolean;
  onAlertsChange: () => void;
  compactCards: boolean;
  onCompactChange: () => void;
  onLogout: () => void;
};

function Preference({ title, description, enabled, onChange }: {
  title: string;
  description: string;
  enabled: boolean;
  onChange: () => void;
}) {
  return (
    <div className="preference-row">
      <div><strong>{title}</strong><small>{description}</small></div>
      <button type="button" role="switch" aria-checked={enabled} className={`preference-switch ${enabled ? "enabled" : ""}`} onClick={onChange} aria-label={`${title}: ${enabled ? "on" : "off"}`}><i /></button>
    </div>
  );
}

export default function ProfileScreen({ profile, alertsEnabled, onAlertsChange, compactCards, onCompactChange, onLogout }: Props) {
  return (
    <section className="screen-page">
      <div className="page-title-row">
        <div><p className="section-kicker">YOUR RIDER ACCOUNT</p><h1>Profile & settings</h1><p className="page-subtitle">Your partner details and app preferences.</p></div>
        <span className="verified-badge">✓ Demo partner</span>
      </div>

      <div className="profile-layout">
        <div className="profile-main-column">
          <section className="profile-panel">
            <div className="profile-card">
              <div className="profile-avatar">{profile.name.split(" ").map((part) => part[0]).join("").slice(0, 2)}</div>
              <div><p className="section-kicker">DELIVERY PARTNER</p><h2>{profile.name}</h2><span className="profile-rating">★ {profile.rating.toFixed(1)} <small>Rider rating</small></span></div>
              <span className="verified-badge">✓ Active demo account</span>
            </div>
            <div className="profile-details">
              <div><span>Delivery zone</span><strong>{profile.area}</strong></div>
              <div><span>Partner ID</span><strong>RF-ARJUN-126</strong></div>
              <div><span>Vehicle</span><strong>Motorbike · KA 03 (demo)</strong></div>
              <div><span>Deliveries completed</span><strong>{profile.totalDeliveries.toLocaleString("en-IN")}</strong></div>
            </div>
            <p className="profile-disclaimer">Demo profile details. Secure sign-in, identity checks, and vehicle-document onboarding require a production partner account.</p>
          </section>

          <section className="settings-card">
            <div className="panel-heading"><div><p className="section-kicker">MAKE IT YOURS</p><h2>App preferences</h2></div><span className="local-only-label">PREVIEW ONLY</span></div>
            <Preference title="Browser offer alerts" description="Show a browser notification when new offers arrive while you're online." enabled={alertsEnabled} onChange={onAlertsChange} />
            <Preference title="Compact delivery cards" description="Use a tighter layout when scanning your list." enabled={compactCards} onChange={onCompactChange} />
            {compactCards && <p className="preference-confirmation">Compact preference enabled for this session. Delivery card layout is ready to use.</p>}
            <button type="button" className="logout-action" onClick={onLogout}>Sign out of demo account</button>
          </section>
        </div>

        <aside className="profile-side-column">
          <section className="safety-card">
            <span className="safety-icon">✳</span><p className="section-kicker">RIDE SAFE</p><h2>Look out for yourself and the road.</h2>
            <ul><li>Wear your helmet on every trip.</li><li>Check the pickup name before collecting.</li><li>Never share one-time passcodes.</li></ul>
          </section>
          <section className="help-card">
            <p className="section-kicker">NEED A HAND?</p><h2>Help & support</h2>
            <details><summary>My delivery is delayed</summary><p>Contact the connected delivery platform through its rider app. Platform support is not linked in this demo.</p></details>
            <details><summary>I need to cancel an accepted trip</summary><p>Use your platform's rider support flow. The demo can't notify Swiggy or Zomato about cancellations.</p></details>
            <details><summary>Where can I see my real payout?</summary><p>Real payout statements remain in the platform partner app until an authorized payout integration is configured.</p></details>
          </section>
        </aside>
      </div>
    </section>
  );
}
