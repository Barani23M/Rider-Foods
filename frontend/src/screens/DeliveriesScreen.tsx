import { useMemo, useState } from "react";
import EmptyState from "../components/EmptyState";
import PartnerJobCard from "../components/PartnerJobCard";
import type { JobAction, JobsFilter, PartnerJob } from "../types";

type Props = {
  jobs: PartnerJob[];
  filter: JobsFilter;
  online: boolean;
  loading: boolean;
  busy: string;
  onFilterChange: (filter: JobsFilter) => void;
  onJobAction: (job: PartnerJob, action: JobAction) => void;
};

const headings: Record<JobsFilter, { kicker: string; title: string }> = {
  available: { kicker: "PICK YOUR NEXT RIDE", title: "Delivery offers" },
  active: { kicker: "YOUR CURRENT RUNS", title: "Active deliveries" },
  completed: { kicker: "YOUR RIDER TRACK RECORD", title: "Delivery history" },
};

export default function DeliveriesScreen({
  jobs,
  filter,
  online,
  loading,
  busy,
  onFilterChange,
  onJobAction,
}: Props) {
  const [query, setQuery] = useState("");
  const [platform, setPlatform] = useState<"All platforms" | "Swiggy" | "Zomato">("All platforms");
  const [sort, setSort] = useState<"recommended" | "payout" | "distance">("recommended");

  const visibleJobs = useMemo(() => {
    const search = query.trim().toLowerCase();
    const result = jobs.filter((job) => {
      const matchesPlatform = platform === "All platforms" || platform === job.platform;
      const matchesQuery = !search ||
        job.restaurant.toLowerCase().includes(search) ||
        job.id.toLowerCase().includes(search) ||
        job.pickupAddress.toLowerCase().includes(search) ||
        job.dropAddress.toLowerCase().includes(search);
      return matchesPlatform && matchesQuery;
    });
    if (sort === "payout") return result.sort((a, b) => b.payout - a.payout);
    if (sort === "distance") return result.sort((a, b) => a.distanceKm - b.distanceKm);
    return result;
  }, [jobs, platform, query, sort]);

  const currentHeading = headings[filter];

  return (
    <section className="screen-page">
      <div className="page-title-row">
        <div><p className="section-kicker">{currentHeading.kicker}</p><h1>{currentHeading.title}</h1><p className="page-subtitle">Choose the work that fits your route and your day.</p></div>
        <div className={`online-indicator ${online ? "online" : ""}`}><i />{online ? "Available for offers" : "You're offline"}</div>
      </div>

      <div className="delivery-toolbar">
        <div className="filter-tabs delivery-tabs" role="tablist" aria-label="Delivery status">
          {([
            ["available", "Offers"],
            ["active", "Active"],
            ["completed", "History"],
          ] as const).map(([id, label]) => (
            <button type="button" role="tab" aria-selected={filter === id} className={filter === id ? "selected" : ""} key={id} onClick={() => onFilterChange(id)}>{label}</button>
          ))}
        </div>
        <label className="delivery-search"><span aria-hidden="true">⌕</span><input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search restaurants, areas, order ID" /></label>
        <label className="select-control"><span>Platform</span><select value={platform} onChange={(event) => setPlatform(event.target.value as typeof platform)}><option>All platforms</option><option>Swiggy</option><option>Zomato</option></select></label>
        <label className="select-control sort-control"><span>Sort by</span><select value={sort} onChange={(event) => setSort(event.target.value as typeof sort)}><option value="recommended">Recommended</option><option value="payout">Highest payout</option><option value="distance">Shortest distance</option></select></label>
      </div>

      {filter === "available" && !online && <div className="offline-banner"><span>◉</span><div><strong>You're offline right now</strong><small>Turn your status on from Home to accept new delivery offers.</small></div></div>}
      <div className="results-caption"><span>{loading ? "Loading deliveries…" : `${visibleJobs.length} ${visibleJobs.length === 1 ? "delivery" : "deliveries"}`}</span><span>Sample platform feed</span></div>
      {loading ? <div className="loading-panel"><i /><span>Getting your deliveries…</span></div> : visibleJobs.length ? (
        <div className="job-list deliveries-list">
          {visibleJobs.map((job) => <PartnerJobCard key={job.id} job={job} online={online} busy={busy === job.id} onAction={onJobAction} />)}
        </div>
      ) : (
        <EmptyState icon={filter === "available" ? "⌁" : filter === "active" ? "🛵" : "✓"} title={query || platform !== "All platforms" ? "No deliveries match those filters" : filter === "available" ? "No offers just yet" : filter === "active" ? "No active deliveries" : "No completed deliveries yet"} description={query || platform !== "All platforms" ? "Try a different search or platform filter." : filter === "available" ? "Stay online and we'll show new demo offers here." : "Your delivery activity will appear here."} />
      )}
    </section>
  );
}
