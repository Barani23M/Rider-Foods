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
  const [password, setPassword] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  function chooseMode(nextMode: AuthMode) {
    setMode(nextMode);
    onModeChange(nextMode);
    setError("");
  }

  async function submitCredentials(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      await api(mode === "register" ? "/api/auth/register" : "/api/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          ...(mode === "register" ? { name } : {}),
          phone,
          password,
          role: "RIDER",
        }),
      });
      onAuthenticated();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not authenticate your account.");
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
            <span className="auth-environment-tag">RIDER ACCOUNT</span>
          </div>
          <div className="auth-environment-banner">
            <span className="auth-environment-icon">i</span>
            <span><strong>Account security</strong><small>Sign in with a password. Phone verification is not active, so new accounts remain pending.</small></span>
          </div>
              <p className="section-kicker">{mode === "register" ? "START YOUR PARTNER PROFILE" : "RIDER PARTNER ACCESS"}</p>
              <h2>{mode === "register" ? "Ride with Rider Foods" : "Welcome back"}</h2>
              <p className="auth-subtitle">{mode === "register" ? "Create a secure account with your mobile number and password." : "Use the mobile number and password linked to your account."}</p>
              <div className="auth-mode-tabs" role="tablist" aria-label="Account access">
                <button type="button" role="tab" aria-selected={mode === "register"} className={mode === "register" ? "selected" : ""} onClick={() => chooseMode("register")}>Create account</button>
                <button type="button" role="tab" aria-selected={mode === "login"} className={mode === "login" ? "selected" : ""} onClick={() => chooseMode("login")}>Log in</button>
              </div>
              <form className="auth-form" onSubmit={submitCredentials}>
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
                <label>
                  <span>Password</span>
                  <input
                    autoComplete={mode === "register" ? "new-password" : "current-password"}
                    minLength={mode === "register" ? 10 : undefined}
                    maxLength={72}
                    required
                    type="password"
                    value={password}
                    onChange={(event) => setPassword(event.target.value)}
                    placeholder={mode === "register" ? "At least 10 characters" : "Enter your password"}
                  />
                </label>
                {mode === "register" && <p className="auth-field-note">Choose at least 10 characters. Your password is stored as a one-way hash.</p>}
                {error && <p className="auth-error" role="alert">{error}</p>}
                <button className="auth-primary-button" type="submit" disabled={busy}>
                  {busy ? "Please wait…" : mode === "register" ? "Create account" : "Log in"}
                  {!busy && <span aria-hidden="true">→</span>}
                </button>
              </form>
        </div>
        <p className="auth-privacy-note">Rider Foods Partner <span>·</span> Secure password sign-in <span>·</span> Phone verification is pending</p>
      </section>
    </main>
  );
}
