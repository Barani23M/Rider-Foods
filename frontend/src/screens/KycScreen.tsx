import { useState } from "react";
import { api } from "../api";

type Props = {
  onComplete: () => void;
};

export default function KycScreen({ onComplete }: Props) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function completeDemoOnboarding() {
    setBusy(true);
    setError("");
    try {
      await api("/api/auth/complete-demo-kyc", { method: "POST" });
      onComplete();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not complete demo onboarding.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="kyc-page">
      <header className="kyc-topbar">
        <a className="brand" href="#" onClick={(event) => event.preventDefault()} aria-label="Rider Foods">
          <span className="brand-mark">r<span>.</span></span>
          <span>Rider<span className="brand-light">Foods</span></span>
        </a>
        <span className="demo-pill"><i /> DEMO ONBOARDING</span>
      </header>
      <section className="kyc-card">
        <div className="kyc-step-label"><span>02</span><i /> PARTNER VERIFICATION PREVIEW</div>
        <h1>Get ready to ride</h1>
        <p className="kyc-intro">Delivery platforms may require identity and liveness checks before activating a rider. This preview explains those steps without collecting your documents or face data.</p>
        <div className="kyc-requirements">
          <article>
            <span className="kyc-icon">ID</span>
            <div><small>IDENTITY</small><h2>Government ID check</h2><p>An authorized verification provider handles any Aadhaar or other identity check in production.</p></div>
            <span className="preview-chip">PROVIDER REQUIRED</span>
          </article>
          <article>
            <span className="kyc-icon selfie-icon">◎</span>
            <div><small>LIVENESS</small><h2>Selfie verification</h2><p>A production liveness check must be performed by an approved provider with clear consent.</p></div>
            <span className="preview-chip">NOT CAPTURED</span>
          </article>
        </div>
        <div className="kyc-privacy"><span>⌑</span><p><strong>No Aadhaar or selfie data is collected here.</strong><br />Do not upload documents or enter an Aadhaar number. The button below only marks this local demo step complete; it does not verify your identity.</p></div>
        {error && <p className="auth-error" role="alert">{error}</p>}
        <button className="auth-primary-button" type="button" onClick={completeDemoOnboarding} disabled={busy}>{busy ? "Updating demo account…" : "Complete demo onboarding →"}</button>
        <p className="kyc-disclaimer">Demo status only · Not an Aadhaar authentication or KYC result</p>
      </section>
    </main>
  );
}
