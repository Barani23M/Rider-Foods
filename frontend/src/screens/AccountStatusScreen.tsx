import { useState, type FormEvent } from "react";
import LiveLocationMap from "../components/LiveLocationMap";

type Account = {
  id: string;
  name: string;
  phone: string;
  role: "RIDER" | "CUSTOMER";
  registrationStatus: "PENDING_VERIFICATION" | "VERIFIED";
  identityStatus: "NOT_STARTED" | "VERIFIED";
  createdAt: string;
};

type Props = {
  account: Account;
  busy: boolean;
  error: string;
  localPreview: boolean;
  onOpenPreview: () => void;
  onLogout: () => void;
};

export default function AccountStatusScreen({
  account,
  busy,
  error,
  localPreview,
  onOpenPreview,
  onLogout,
}: Props) {
  const [helpOpen, setHelpOpen] = useState(false);
  const supportEmail = import.meta.env.VITE_SUPPORT_EMAIL?.trim();

  function signOut(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onLogout();
  }

  return (
    <main className="account-status-page">
      <section className="account-status-card">
        <a className="brand account-status-brand" href="#" onClick={(event) => event.preventDefault()} aria-label="Rider Foods">
          <span className="brand-mark">r.</span>
          <span>Rider<span className="brand-light">Foods</span></span>
        </a>
        <div className="account-status-icon" aria-hidden="true">✓</div>
        <p className="section-kicker">RIDER PARTNER ACCOUNT</p>
        <h1>Account created</h1>
        <p className="account-status-intro">
          You’re signed in, {account.name}. Your account details are saved. Complete phone and identity verification before rider services can be activated.
        </p>

        <div className="account-details">
          <div><span>Mobile number</span><strong>+91 {account.phone}</strong></div>
          <div><span>Account type</span><strong>{account.role === "RIDER" ? "Rider partner" : "Customer"}</strong></div>
        </div>

        <div className="account-verification-list">
          <div>
            <span className="account-verification-icon">1</span>
            <span><strong>Phone verification</strong><small>Pending · SMS provider not configured</small></span>
            <span className="account-pending-pill">PENDING</span>
          </div>
        </div>

        <section className="identity-journey" aria-labelledby="identity-journey-title">
          <p className="section-kicker">RIDER IDENTITY CHECK</p>
          <h2 id="identity-journey-title">Verify your identity securely</h2>
          <p className="identity-journey-intro">
            Identity checks must be completed by an approved verification provider. Rider Foods does not capture or store your selfie or identity documents.
          </p>

          <div className="identity-provider-notice" role="status">
            <strong>Verification provider not connected</strong>
            <span>Camera access and document submission are unavailable until Rider Foods configures an approved provider.</span>
          </div>

          <ol className="identity-steps">
            <li>
              <span className="identity-step-number">01</span>
              <div>
                <strong>Selfie and liveness check</strong>
                <p>When enabled, the provider will request camera access after your consent. Use bright, even lighting; face the camera; remove glasses, mask, and helmet.</p>
              </div>
              <span className="identity-step-status">NOT READY</span>
            </li>
            <li>
              <span className="identity-step-number">02</span>
              <div>
                <strong>Aadhaar verification</strong>
                <p>The provider-hosted flow will explain consent and capture requirements. Do not send Aadhaar details or images through Rider Foods chat or support.</p>
              </div>
              <span className="identity-step-status">NOT READY</span>
            </li>
            <li>
              <span className="identity-step-number">03</span>
              <div>
                <strong>PAN fallback and support</strong>
                <p>If the provider cannot verify the primary document, it may offer a PAN check. The provider determines match results and thresholds; Rider Foods does not apply an unverified “90%” face score.</p>
              </div>
              <span className="identity-step-status">NOT READY</span>
            </li>
          </ol>

          <button type="button" className="identity-start-button" disabled title="An approved identity provider must be configured first">
            Start secure verification
          </button>
          {supportEmail ? (
            <a className="identity-help-button" href={`mailto:${supportEmail}?subject=Rider%20identity%20verification%20help`}>
              Contact help
            </a>
          ) : (
            <button type="button" className="identity-help-button" onClick={() => setHelpOpen(true)}>
              Contact help
            </button>
          )}
          {!supportEmail && <p className="identity-help-note">Support email is not configured. Contact your Rider Foods administrator for onboarding help.</p>}

          {helpOpen && (
            <div className="identity-help-dialog-backdrop" onMouseDown={(event) => {
              if (event.target === event.currentTarget) setHelpOpen(false);
            }}>
              <section className="identity-help-dialog" role="dialog" aria-modal="true" aria-labelledby="identity-help-title">
                <button type="button" onClick={() => setHelpOpen(false)} aria-label="Close help">×</button>
                <h3 id="identity-help-title">Verification help</h3>
                <p>Rider Foods has not configured a support contact yet. Please contact your Rider Foods onboarding administrator. Do not send Aadhaar, PAN, or selfie images by email or chat.</p>
              </section>
            </div>
          )}
        </section>

        <div className="account-status-note">
          Phone and identity status stay pending until approved providers complete verification. Never share raw Aadhaar, PAN, or selfie data with Rider Foods.
        </div>

        {account.role === "RIDER" && <LiveLocationMap />}

        {error && <p className="auth-error" role="alert">{error}</p>}
        {localPreview && (
          <button type="button" className="account-preview-button" onClick={onOpenPreview}>
            Open rider app preview
          </button>
        )}
        <form onSubmit={signOut}>
          <button className="account-signout-button" type="submit" disabled={busy}>
            {busy ? "Signing out…" : "Sign out"}
          </button>
        </form>
      </section>
    </main>
  );
}
