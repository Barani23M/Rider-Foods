import { money } from "../api";
import EmptyState from "../components/EmptyState";
import LiveLocationMap from "../components/LiveLocationMap";
import PartnerJobCard from "../components/PartnerJobCard";
import type { DashboardTab, JobAction, PartnerJob, RiderProfile } from "../types";

type Props = {
  profile: RiderProfile;
  offers: PartnerJob[];
  activeJobs: PartnerJob[];
  busy: string;
  localPreview: boolean;
  onToggleOnline: () => void;
  onJobAction: (job: PartnerJob, action: JobAction) => void;
  onNavigate: (tab: DashboardTab, filter?: "available" | "active") => void;
};

export default function DashboardScreen({
  profile,
  offers,
  activeJobs,
  busy,
  localPreview,
  onToggleOnline,
  onJobAction,
  onNavigate,
}: Props) {
  const hour = new Date().getHours();
  const greeting = hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";

  return (
    <>
      <section className="welcome-row">
        <div>
          <p className="eyebrow"><span className="eyebrow-dot" /> YOUR RIDER DASHBOARD</p>
          <h1>{greeting}, {profile.name.split(" ")[0]} <span className="wave">✦</span></h1>
          <p className="welcome-subtitle">Your time. Your route. Your next earning starts here.</p>
        </div>
        <div className="welcome-art" aria-hidden="true">
          <div className="art-orbit orbit-large" />
          <div className="art-orbit orbit-small" />
          <span className="art-scooter">🛵</span>
          <span className="art-spark">✦</span>
          <span className="art-caption">RIDE AT YOUR PACE</span>
        </div>
        <button
          type="button"
          className={`availability ${profile.online ? "is-online" : ""}`}
          onClick={onToggleOnline}
          disabled={busy === "availability"}
          aria-pressed={profile.online}
        >
          <span className="availability-dot" />
          <span><small>YOUR STATUS</small><strong>{busy === "availability" ? "Updating…" : profile.online ? "You're online" : "You're offline"}</strong></span>
          <span className="toggle"><i /></span>
        </button>
      </section>

      <div className={`feed-notice ${localPreview ? "local-preview-notice" : ""}`}><span>ⓘ</span>
        {localPreview
          ? "LOCAL PREVIEW: Dummy OTP does not verify your phone or identity. Use Rider Foods customer orders only; no external platform account is connected."
          : "Offers come from Rider Foods customer-app orders. External delivery-platform feeds are not connected."}
      </div>

      <section className="stats-grid" aria-label="Today's performance">
        <article className="stat-card earnings-stat">
          <div className="stat-top"><span className="stat-icon">₹</span><span className="stat-trend">TODAY</span></div>
          <strong>{money(profile.earningsToday)}</strong><span className="stat-label">Today's earnings</span>
          <div className="stat-line"><i style={{ width: `${Math.min(100, profile.earningsToday / 12)}%` }} /></div>
          <small>Every trip adds up</small>
        </article>
        <article className="stat-card">
          <div className="stat-top"><span className="stat-icon green-icon">✓</span><span className="stat-trend">TODAY</span></div>
          <strong>{profile.deliveriesToday}</strong><span className="stat-label">Completed deliveries</span>
          <div className="stat-foot"><span className="mini-dot" /> Smooth rides, happy customers</div>
        </article>
        <article className="stat-card">
          <div className="stat-top"><span className="stat-icon yellow-icon">★</span><span className="stat-trend">LIFETIME</span></div>
          <strong>{profile.rating.toFixed(1)}<span className="stat-out-of"> / 5</span></strong><span className="stat-label">Your rider rating</span>
          <div className="star-row">★★★★★ <small>Rider favourite</small></div>
        </article>
        <article className="stat-card">
          <div className="stat-top"><span className="stat-icon purple-icon">↗</span><span className="stat-trend">LIFETIME</span></div>
          <strong>{profile.totalDeliveries.toLocaleString("en-IN")}</strong><span className="stat-label">Deliveries completed</span>
          <div className="stat-foot">You're building a great streak.</div>
        </article>
      </section>

      <LiveLocationMap />

      <section className="dashboard-columns">
        <div className="screen-section">
          <div className="section-heading-row">
            <div><p className="section-kicker">KEEP THINGS MOVING</p><h2>Active deliveries <span className="heading-count">{activeJobs.length}</span></h2></div>
            <button type="button" className="text-button" onClick={() => onNavigate("orders", "active")}>View all →</button>
          </div>
          {activeJobs.length ? (
            <div className="job-list">
              {activeJobs.slice(0, 1).map((job) => <PartnerJobCard key={job.id} job={job} online={profile.online} busy={busy === job.id} onAction={onJobAction} />)}
            </div>
          ) : <EmptyState icon="🛵" title="No deliveries in progress" description="Accept an offer to start your next trip." />}
        </div>

        <div className="screen-section">
          <div className="section-heading-row">
            <div><p className="section-kicker">FRESH FROM YOUR AREA</p><h2>New offers <span className="heading-count">{offers.length}</span></h2></div>
            <button type="button" className="text-button" onClick={() => onNavigate("orders", "available")}>All offers →</button>
          </div>
          {offers.length ? (
            <div className="job-list">
              {offers.slice(0, 2).map((job) => <PartnerJobCard key={job.id} job={job} online={profile.online} busy={busy === job.id} onAction={onJobAction} />)}
            </div>
          ) : <EmptyState icon="⌁" title="No fresh offers yet" description="Stay online and check back in a moment." />}
        </div>
      </section>
    </>
  );
}
