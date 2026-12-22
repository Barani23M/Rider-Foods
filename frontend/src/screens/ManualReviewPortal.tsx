import { useCallback, useEffect, useState, type FormEvent } from "react";
import { api } from "../api";

type ReviewItem = {
  id: string;
  riderId: string;
  riderName: string;
  riderPhone: string;
  documentType: "AADHAAR" | "PAN";
  submittedAt: string;
};

const reasons = [
  ["IMAGE_UNCLEAR", "Selfie was unclear"],
  ["DOCUMENT_UNCLEAR", "Document photo was unclear"],
  ["DETAILS_MISMATCH", "Details did not match"],
  ["OTHER", "Other review issue"],
];

export default function ManualReviewPortal() {
  const [authenticated, setAuthenticated] = useState(false);
  const [checking, setChecking] = useState(true);
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [items, setItems] = useState<ReviewItem[]>([]);
  const [selectedId, setSelectedId] = useState("");
  const [contactConfirmed, setContactConfirmed] = useState(false);
  const [rejectionReason, setRejectionReason] = useState(reasons[0][0]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  const refresh = useCallback(async () => {
    try {
      const queue = await api<ReviewItem[]>("/api/admin/manual-review/submissions");
      setItems(queue);
      setSelectedId((current) => queue.some((item) => item.id === current) ? current : queue[0]?.id ?? "");
      setError("");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not load the review queue.");
    }
  }, []);

  useEffect(() => {
    let active = true;
    void api<{ authenticated: boolean }>("/api/admin/manual-review/session")
      .then(() => { if (active) setAuthenticated(true); })
      .catch(() => { if (active) setAuthenticated(false); })
      .finally(() => { if (active) setChecking(false); });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (authenticated) void refresh();
  }, [authenticated, refresh]);

  async function login(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      await api("/api/admin/manual-review/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ username, password }),
      });
      setPassword("");
      setAuthenticated(true);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not sign in.");
    } finally {
      setBusy(false);
    }
  }

  async function decide(decision: "APPROVE" | "REJECT") {
    if (!selectedId) return;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await api(`/api/admin/manual-review/submissions/${selectedId}/decision`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          decision,
          contactConfirmed: decision === "APPROVE" && contactConfirmed,
          rejectionReason: decision === "REJECT" ? rejectionReason : null,
        }),
      });
      setContactConfirmed(false);
      setNotice(decision === "APPROVE"
        ? "Rider approved. The active application copies of both photos were deleted."
        : "Submission rejected. The active application copies of both photos were deleted.");
      await refresh();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not record this review decision.");
    } finally {
      setBusy(false);
    }
  }

  async function logout() {
    setBusy(true);
    try {
      await api("/api/admin/manual-review/logout", { method: "POST" });
      setAuthenticated(false);
      setItems([]);
      setSelectedId("");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not sign out.");
    } finally {
      setBusy(false);
    }
  }

  if (checking) return <main className="manual-review-page"><p>Checking admin access…</p></main>;
  if (!authenticated) {
    return (
      <main className="manual-review-page">
        <form className="manual-review-login" onSubmit={(event) => void login(event)}>
          <a className="brand account-status-brand" href="/login">Rider<span className="brand-light">Foods</span></a>
          <p className="section-kicker">RESTRICTED ADMIN AREA</p>
          <h1>Manual review sign in</h1>
          <p>Use the admin credentials configured on the Rider Foods server.</p>
          <label>Username<input autoComplete="username" value={username} onChange={(event) => setUsername(event.target.value)} required /></label>
          <label>Password<input type="password" autoComplete="current-password" value={password} onChange={(event) => setPassword(event.target.value)} required /></label>
          {error && <p className="auth-error" role="alert">{error}</p>}
          <button type="submit" disabled={busy}>{busy ? "Signing in…" : "Sign in"}</button>
          <a href="/login">Back to rider sign in</a>
        </form>
      </main>
    );
  }

  const selected = items.find((item) => item.id === selectedId);
  return (
    <main className="manual-review-page">
      <header className="manual-review-header">
        <div><p className="section-kicker">RIDER FOODS · RESTRICTED</p><h1>Manual verification queue</h1></div>
        <div><button type="button" onClick={() => void refresh()}>Refresh</button><button type="button" onClick={() => void logout()} disabled={busy}>Sign out</button></div>
      </header>
      <p className="manual-review-warning">
        Review only what is needed. This is a manual onboarding decision, not an official Aadhaar/PAN check. Do not copy, download, or include document numbers in notes.
      </p>
      {error && <p className="auth-error" role="alert">{error}</p>}
      {notice && <p className="manual-review-notice" role="status">{notice}</p>}
      <div className="manual-review-layout">
        <aside className="manual-review-queue">
          <h2>Waiting ({items.length})</h2>
          {items.length === 0 && <p>No riders are waiting for review.</p>}
          {items.map((item) => (
            <button type="button" key={item.id} className={selectedId === item.id ? "selected" : ""} onClick={() => {
              setSelectedId(item.id);
              setContactConfirmed(false);
              setNotice("");
            }}>
              <strong>{item.riderName}</strong>
              <span>{item.documentType} · {item.riderPhone}</span>
              <small>{new Date(item.submittedAt).toLocaleString()}</small>
            </button>
          ))}
        </aside>
        {selected ? (
          <section className="manual-review-detail">
            <h2>{selected.riderName}</h2>
            <p>{selected.riderPhone} · {selected.documentType} · Submitted {new Date(selected.submittedAt).toLocaleString()}</p>
            <div className="manual-review-images">
              <figure><img src={`/api/admin/manual-review/submissions/${selected.id}/selfie`} alt="Rider selfie submitted for manual review" /><figcaption>Selfie</figcaption></figure>
              <figure><img src={`/api/admin/manual-review/submissions/${selected.id}/document`} alt={`${selected.documentType} front submitted for manual review`} /><figcaption>{selected.documentType} · front</figcaption></figure>
            </div>
            <label className="manual-review-contact">
              <input type="checkbox" checked={contactConfirmed} onChange={(event) => setContactConfirmed(event.target.checked)} />
              I contacted this rider using the provided number and manually reviewed the submission.
            </label>
            <div className="manual-review-actions">
              <button type="button" className="manual-approve" disabled={busy || !contactConfirmed} onClick={() => void decide("APPROVE")}>Approve rider</button>
              <label>Rejection reason
                <select value={rejectionReason} onChange={(event) => setRejectionReason(event.target.value)}>
                  {reasons.map(([value, label]) => <option value={value} key={value}>{label}</option>)}
                </select>
              </label>
              <button type="button" className="manual-reject" disabled={busy} onClick={() => void decide("REJECT")}>Reject and request resubmission</button>
            </div>
          </section>
        ) : (
          <section className="manual-review-detail manual-review-empty"><h2>Select a pending rider</h2><p>Submitted photos are only available to this signed-in reviewer and are deleted from the active record after a decision.</p></section>
        )}
      </div>
    </main>
  );
}
