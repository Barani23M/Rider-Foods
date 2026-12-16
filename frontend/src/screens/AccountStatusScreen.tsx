import type { FormEvent } from "react";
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
  onLogout: () => void;
};

export default function AccountStatusScreen({ account, busy, error, onLogout }: Props) {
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
          <div>
            <span className="account-verification-icon">2</span>
            <span><strong>Identity verification</strong><small>Not started · approved provider required</small></span>
            <span className="account-pending-pill">PENDING</span>
          </div>
        </div>

        <div className="account-status-note">
          Rider Foods does not collect Aadhaar numbers or selfie data in this flow. Real verification must be completed through approved providers.
        </div>

        {account.role === "RIDER" && <LiveLocationMap />}

        {error && <p className="auth-error" role="alert">{error}</p>}
        <form onSubmit={signOut}>
          <button className="account-signout-button" type="submit" disabled={busy}>
            {busy ? "Signing out…" : "Sign out"}
          </button>
        </form>
      </section>
    </main>
  );
}
