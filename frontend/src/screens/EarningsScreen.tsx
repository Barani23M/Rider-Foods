import { useMemo } from "react";
import { money } from "../api";
import EmptyState from "../components/EmptyState";
import type { PartnerJob, RiderProfile } from "../types";

type Props = {
  profile: RiderProfile;
  completedJobs: PartnerJob[];
  loading: boolean;
  onShowPayoutInfo: () => void;
};

export default function EarningsScreen({ profile, completedJobs, loading, onShowPayoutInfo }: Props) {
  const average = useMemo(
    () => completedJobs.length ? Math.round(completedJobs.reduce((total, job) => total + job.payout, 0) / completedJobs.length) : 0,
    [completedJobs],
  );
  const largestPayout = Math.max(...completedJobs.map((job) => job.payout), 1);

  return (
    <section className="screen-page">
      <div className="page-title-row">
        <div><p className="section-kicker">YOUR HARD WORK, ADDED UP</p><h1>Earnings</h1><p className="page-subtitle">A clear view of your completed delivery earnings.</p></div>
        <span className="period-pill"><span /> TODAY · DEMO DATA</span>
      </div>

      <div className="earnings-highlight">
        <div className="earnings-highlight-copy"><span>YOUR EARNINGS TODAY</span><strong>{money(profile.earningsToday)}</strong><small>From {profile.deliveriesToday} completed {profile.deliveriesToday === 1 ? "delivery" : "deliveries"}</small></div>
        <div className="earnings-highlight-art" aria-hidden="true"><span>₹</span><i>✦</i><b>↗</b></div>
      </div>

      <div className="earnings-metrics">
        <article><span>COMPLETED TODAY</span><strong>{profile.deliveriesToday}</strong><small>Successful drop-offs</small></article>
        <article><span>AVERAGE PER DELIVERY</span><strong>{money(average)}</strong><small>Based on demo history</small></article>
        <article><span>STATUS</span><strong className="earned-status"><i /> Earned</strong><small>Delivery pay recorded</small></article>
      </div>

      <div className="earnings-content-grid">
        <section className="earnings-panel">
          <div className="panel-heading"><div><p className="section-kicker">TODAY'S BREAKDOWN</p><h2>By delivery</h2></div><span className="panel-date">{new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "short" }).format(new Date())}</span></div>
          {loading ? <div className="loading-panel"><i /><span>Loading your earnings…</span></div> : completedJobs.length ? (
            <div className="payout-chart" role="img" aria-label="Earnings for each completed demo delivery today">
              {completedJobs.map((job) => (
                <div className="payout-bar-row" key={job.id}>
                  <div className="payout-bar-label"><span>{job.restaurant}<small>{job.platform} · #{job.id.slice(-5)}</small></span><strong>{money(job.payout)}</strong></div>
                  <div className="payout-bar-track"><i style={{ width: `${(job.payout / largestPayout) * 100}%` }} /></div>
                </div>
              ))}
            </div>
          ) : <EmptyState icon="₹" title="Your first payout is waiting" description="Complete a delivery and the earnings will appear here." />}
          <div className="payout-note"><span>ⓘ</span> This preview shows sample delivery pay only. Actual payouts depend on the connected platform.</div>
        </section>

        <aside className="payout-info-card">
          <span className="payout-info-icon">↗</span>
          <p className="section-kicker">PAYOUTS</p>
          <h2>Keep riding.<br />Your pay adds up.</h2>
          <p>Platform settlement schedules, payout methods, and bank details are not connected in this preview.</p>
          <button type="button" onClick={onShowPayoutInfo}>Learn about payouts →</button>
        </aside>
      </div>

      <section className="payout-history">
        <div className="panel-heading"><div><p className="section-kicker">COMPLETED WORK</p><h2>Recent delivery earnings</h2></div><span className="heading-count">{completedJobs.length}</span></div>
        {loading ? <div className="loading-panel"><i /><span>Loading your delivery history…</span></div> : completedJobs.length ? (
          <div className="earnings-list">
            {completedJobs.map((job) => (
              <article className="earning-row" key={job.id}>
                <span className={`earning-platform ${job.platform.toLowerCase().replaceAll(" ", "-")}`}>{job.platform === "Rider Foods" ? "r." : job.platform === "Swiggy" ? "S" : "Z"}</span>
                <div className="earning-order"><strong>{job.restaurant}</strong><small>{job.platform} · Order #{job.id.slice(-5)} · {job.distanceKm.toFixed(1)} km</small></div>
                <span className="earned-pill">Earned</span><strong className="earning-amount">+{money(job.payout)}</strong>
              </article>
            ))}
          </div>
        ) : <EmptyState icon="✓" title="No delivery earnings to show" description="Your completed orders will be listed here." />}
      </section>
    </section>
  );
}
