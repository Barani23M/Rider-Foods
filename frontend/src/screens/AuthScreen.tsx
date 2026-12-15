import { useState, type FormEvent } from "react";
import { api } from "../api";

type Props = {
  initialMode: AuthMode;
  onModeChange: (mode: AuthMode) => void;
  onAuthenticated: () => void;
};

type AuthMode = "register" | "login";

export default function AuthScreen({ initialMode, onModeChange, onAuthenticated }: Props) {
  const [mode, setMode] = useState<AuthMode>(initialMode);
  const [name, setName] = useState("");
  const [phone, setPhone] = useState("");
  const [code, setCode] = useState("");
  const [demoCode, setDemoCode] = useState("");
  const [codeRequested, setCodeRequested] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  function chooseMode(nextMode: AuthMode) {
    setMode(nextMode);
    onModeChange(nextMode);
    setCode("");
    setDemoCode("");
    setCodeRequested(false);
    setError("");
  }

  async function requestCode(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const result = await api<{ demoCode: string }>("/api/auth/request-code", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({
          intent: mode,
          phone,
          ...(mode === "register" ? { name } : {}),
        }),
      });
      setDemoCode(result.demoCode);
      setCodeRequested(true);
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not request a demo verification code.");
    } finally {
      setBusy(false);
    }
  }

  async function verifyCode(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      await api("/api/auth/verify-code", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({ intent: mode, phone, code }),
      });
      onAuthenticated();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not verify the demo code.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-page auth-ui">
      <section className="auth-brand-panel">
        <a className="brand auth-brand" href="#" onClick={(event) => event.preventDefault()} aria-label="Rider Foods">
          <span className="brand-mark">r.</span>
          <span>Rider<span className="brand-light">Foods</span></span>
        </a>
        <div className="auth-brand-copy">
          <span className="auth-kicker">RIDER PARTNER APP</span>
          <h1>Your workday,<br />all in one<br /><span>place.</span></h1>
          <p>Manage availability, deliveries and earnings from a workspace built around your day.</p>
          <div className="auth-workspace-card" aria-hidden="true">
            <div className="auth-workspace-heading">
              <span className="auth-workspace-icon">r.</span>
              <span><strong>Rider workspace</strong><small>Everything in its place</small></span>
              <span className="auth-workspace-menu">•••</span>
            </div>
            <div className="auth-route-map">
              <span className="auth-route-halo auth-route-halo-one" />
              <span className="auth-route-halo auth-route-halo-two" />
              <span className="auth-route-path" />
              <span className="auth-route-stop auth-route-start" />
              <span className="auth-route-stop auth-route-end" />
              <span className="auth-route-pin">↗</span>
              <span className="auth-map-label auth-map-label-one">PICKUP</span>
              <span className="auth-map-label auth-map-label-two">DROP-OFF</span>
            </div>
            <div className="auth-workspace-footer">
              <span><i /> Availability</span><span>Deliveries</span><span>Earnings</span>
            </div>
          </div>
        </div>
        <div className="auth-brand-foot"><span>RIDER FOODS PARTNER</span><span>MADE FOR THE ROAD ↗</span></div>
      </section>

      <section className="auth-form-panel">
        <div className="auth-form-wrap">
          <div className="auth-mobile-brand">
            <span className="brand-mark">r.</span>
            <strong>Rider<span>Foods</span></strong>
            <span className="auth-environment-tag">TEST ENVIRONMENT</span>
          </div>
          <div className="auth-environment-banner">
            <span className="auth-environment-icon">i</span>
            <span><strong>Development environment</strong><small>Verification codes are for testing. No SMS or identity checks are active.</small></span>
          </div>
          {!codeRequested ? (
            <>
              <p className="section-kicker">{mode === "register" ? "START YOUR PARTNER PROFILE" : "RIDER PARTNER ACCESS"}</p>
              <h2>{mode === "register" ? "Ride with Rider Foods" : "Welcome back"}</h2>
              <p className="auth-subtitle">{mode === "register" ? "Create your account to get your rider workspace set up." : "Enter your mobile number to continue to your rider workspace."}</p>
              <div className="auth-mode-tabs" role="tablist" aria-label="Account access">
                <button type="button" role="tab" aria-selected={mode === "register"} className={mode === "register" ? "selected" : ""} onClick={() => chooseMode("register")}>Create account</button>
                <button type="button" role="tab" aria-selected={mode === "login"} className={mode === "login" ? "selected" : ""} onClick={() => chooseMode("login")}>Log in</button>
              </div>
              <form className="auth-form" onSubmit={requestCode}>
                {mode === "register" && (
                  <label>
                    <span>Full name</span>
                    <input autoComplete="name" maxLength={80} required value={name} onChange={(event) => setName(event.target.value)} placeholder="e.g. Arjun Kumar" />
                  </label>
                )}
                <label>
                  <span>Mobile number</span>
                  <div className="phone-input"><span className="auth-country-code">+91 <i /></span><input aria-label="Mobile number" autoComplete="tel-national" inputMode="tel" maxLength={15} required type="tel" value={phone} onChange={(event) => setPhone(event.target.value)} placeholder="Enter your 10-digit number" /></div>
                </label>
                <p className="auth-field-note">Use a test mobile number. A verification code will appear on screen; no text message is sent.</p>
                {error && <p className="auth-error" role="alert">{error}</p>}
                <button className="auth-primary-button" type="submit" disabled={busy}>{busy ? "Sending verification code…" : "Continue with mobile"}<span aria-hidden="true">→</span></button>
              </form>
              <div className="auth-security-note"><span>⌑</span><p>Your mobile number is used to continue this test flow. Don’t enter sensitive identity information.</p></div>
            </>
          ) : (
            <>
              <button className="auth-back-button" type="button" onClick={() => { setCodeRequested(false); setCode(""); setError(""); }}><span aria-hidden="true">←</span> Edit details</button>
              <p className="section-kicker">STEP 2 OF 2 · MOBILE VERIFICATION</p>
              <h2>Verify your number</h2>
              <p className="auth-subtitle">Enter the 6-digit code for <strong>{phone}</strong>. In this development environment, the code is shown below instead of being sent by SMS.</p>
              <div className="demo-code-box"><span>TEST VERIFICATION CODE</span><strong aria-label={`Test verification code ${demoCode}`}>{demoCode}</strong><small>This code is for local testing only.</small></div>
              <form className="auth-form" onSubmit={verifyCode}>
                <label>
                  <span>6-digit code</span>
                  <input className="auth-code-input" aria-label="6-digit verification code" autoComplete="one-time-code" inputMode="numeric" maxLength={6} pattern="[0-9]{6}" required value={code} onChange={(event) => setCode(event.target.value.replace(/\D/g, "").slice(0, 6))} placeholder="000000" />
                </label>
                {error && <p className="auth-error" role="alert">{error}</p>}
                <button className="auth-primary-button" type="submit" disabled={busy}>{busy ? "Verifying number…" : "Verify and continue"}<span aria-hidden="true">→</span></button>
              </form>
              <button className="auth-resend-button" type="button" disabled={busy} onClick={() => { setCodeRequested(false); setCode(""); }}>Use a different number</button>
            </>
          )}
        </div>
        <p className="auth-privacy-note">Rider Foods Partner <span>·</span> Development build <span>·</span> Identity verification is not enabled</p>
      </section>
    </main>
  );
}
