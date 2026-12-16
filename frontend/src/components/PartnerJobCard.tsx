import { useState } from "react";
import { money } from "../api";
import type { JobAction, PartnerJob } from "../types";

type Props = {
  job: PartnerJob;
  online: boolean;
  busy: boolean;
  onAction: (job: PartnerJob, action: JobAction) => void;
};

export default function PartnerJobCard({ job, online, busy, onAction }: Props) {
  const [routeOpen, setRouteOpen] = useState(false);
  const completed = job.status === "DELIVERED";
  const pickupMap = `https://www.openstreetmap.org/search?query=${encodeURIComponent(job.pickupAddress)}`;
  const dropMap = `https://www.openstreetmap.org/search?query=${encodeURIComponent(job.dropAddress)}`;
  const statusLabel = {
    AVAILABLE: "NEW OFFER",
    ASSIGNED: "GO TO RESTAURANT",
    PICKED_UP: "OUT FOR DELIVERY",
    DELIVERED: "DELIVERED",
    DECLINED: "SKIPPED",
  }[job.status];

  return (
    <article className={`job-card ${completed ? "completed-card" : ""}`}>
      <div className="job-main">
        <div className={`platform-logo ${job.platform.toLowerCase()}`} aria-hidden="true">
          {job.platform === "Rider Foods" ? "r." : job.platform === "Swiggy" ? "S" : "Z"}
        </div>
        <div className="job-title-block">
          <div className="job-title-line">
            <h3>{job.restaurant}</h3>
            <span className={`platform-name ${job.platform.toLowerCase()}`}>{job.platform}</span>
          </div>
          <p>Order #{job.id.slice(-5)} <span>·</span> {job.items}</p>
        </div>
        <div className="job-payout">
          <strong>{money(job.payout)}</strong>
          <small>{job.distanceKm.toFixed(1)} km · ~{job.estimatedMinutes} min</small>
        </div>
      </div>

      <div className="route">
        <div className="route-line" aria-hidden="true">
          <span className="route-dot pickup-dot" /><i /><span className="route-dot drop-dot" />
        </div>
        <div className="route-stops">
          <div><small>PICK UP</small><strong>{job.pickupAddress}</strong></div>
          <div><small>DROP OFF · {job.customer}</small><strong>{job.dropAddress}</strong></div>
        </div>
      </div>

      <div className="job-footer">
        <span className={`status-chip ${job.status.toLowerCase()}`}><i />{statusLabel}</span>
        <div className="job-actions">
          <button type="button" className="route-button" onClick={() => setRouteOpen((open) => !open)}>
            {routeOpen ? "Hide route" : "Route details"}
          </button>
          {job.status === "AVAILABLE" && <>
            <button type="button" className="decline-button" disabled={busy} onClick={() => onAction(job, "decline")}>Skip</button>
            <button type="button" className="accept-button" disabled={!online || busy} onClick={() => onAction(job, "accept")}>
              {busy ? "Working…" : "Accept delivery →"}
            </button>
          </>}
          {job.status === "ASSIGNED" && (
            <button type="button" className="accept-button" disabled={busy} onClick={() => onAction(job, "pickup")}>
              {busy ? "Updating…" : "Confirm pickup →"}
            </button>
          )}
          {job.status === "PICKED_UP" && (
            <button type="button" className="accept-button" disabled={busy} onClick={() => onAction(job, "deliver")}>
              {busy ? "Updating…" : "Complete delivery ✓"}
            </button>
          )}
          {completed && <span className="completed-payout">+{money(job.payout)} earned</span>}
        </div>
      </div>

      {routeOpen && (
        <div className="route-links">
          <a href={pickupMap} target="_blank" rel="noreferrer">Open pickup in Maps ↗</a>
          <a href={dropMap} target="_blank" rel="noreferrer">Open drop-off in Maps ↗</a>
        </div>
      )}
      {!online && job.status === "AVAILABLE" && <small className="offline-hint">Go online to accept delivery offers.</small>}
    </article>
  );
}
