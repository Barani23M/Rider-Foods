import { useState, type FormEvent } from "react";
import { api } from "../api";

type Props = {
  initialMode: AuthMode;
  localOtpEnabled: boolean;
  onModeChange: (mode: AuthMode) => void;
  onAuthenticated: () => void;
};

type AuthMode = "register" | "login";

export default function AuthScreen({ initialMode, localOtpEnabled, onModeChange, onAuthenticated }: Props) {
  const [mode, setMode] = useState<AuthMode>(initialMode);
  const [loginMethod, setLoginMethod] = useState<"password" | "local-otp">("password");
  const [name, setName] = useState("");
  const [phone, setPhone] = useState("");
  const [password, setPassword] = useState("");
  const [otp, setOtp] = useState("");
  const [devCode, setDevCode] = useState("");
  const [otpRequested, setOtpRequested] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  function chooseMode(nextMode: AuthMode) {
    setMode(nextMode);
    setLoginMethod("password");
    setOtp("");
    setDevCode("");
    setOtpRequested(false);
    onModeChange(nextMode);
    setError("");
  }

  async function requestLocalOtp() {
    setError("");
    if (!/^(?:\+?91)?[6-9]\d{9}$/.test(phone.replace(/\s+/g, ""))) {
      setError("Enter a valid 10-digit Indian mobile number.");
      return;
    }

    setBusy(true);
    try {
      const challenge = await api<{ devCode: string; localOnly: boolean }>("/api/auth/local-otp/request-code", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ phone }),
      });
      if (!challenge.localOnly || !challenge.devCode) {
        throw new Error("The server did not return a local preview code.");
      }
      setDevCode(challenge.devCode);
      setOtpRequested(true);
      setOtp("");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not request the local preview code.");
    } finally {
      setBusy(false);
    }
  }

  async function submitCredentials(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const useLocalOtp = mode === "login" && loginMethod === "local-otp";
      if (useLocalOtp && !otpRequested) {
        setError("Request a local preview code first.");
        return;
      }
      await api(mode === "register" ? "/api/auth/register" : useLocalOtp ? "/api/auth/local-otp/login" : "/api/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          ...(mode === "register" ? { name } : {}),
          phone,
          ...(useLocalOtp ? { code: otp } : { password }),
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
            <span><strong>{localOtpEnabled ? "Local preview access" : "Account security"}</strong><small>{localOtpEnabled
              ? "A fixed test OTP is available locally. No SMS is sent and this does not verify phone or identity."
              : "Sign in with a password. Phone verification is not active, so new accounts remain pending."}</small></span>
          </div>
              <p className="section-kicker">{mode === "register" ? "START YOUR PARTNER PROFILE" : "RIDER PARTNER ACCESS"}</p>
              <h2>{mode === "register" ? "Ride with Rider Foods" : "Welcome back"}</h2>
              <p className="auth-subtitle">{mode === "register" ? "Create a secure account with your mobile number and password." : loginMethod === "local-otp" ? "Use the local-only test code for an existing rider account." : "Use the mobile number and password linked to your account."}</p>
              <div className="auth-mode-tabs" role="tablist" aria-label="Account access">
                <button type="button" role="tab" aria-selected={mode === "register"} className={mode === "register" ? "selected" : ""} onClick={() => chooseMode("register")}>Create account</button>
                <button type="button" role="tab" aria-selected={mode === "login"} className={mode === "login" ? "selected" : ""} onClick={() => chooseMode("login")}>Log in</button>
              </div>
              {mode === "login" && localOtpEnabled && (
                <button
                  type="button"
                  className="auth-local-otp-switch"
                  onClick={() => {
                    setLoginMethod((current) => current === "password" ? "local-otp" : "password");
                    setOtp("");
                    setDevCode("");
                    setOtpRequested(false);
                    setError("");
                  }}
                >
                  {loginMethod === "password" ? "Use local preview OTP instead" : "Use password instead"}
                </button>
              )}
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
                {(mode === "register" || loginMethod === "password") ? (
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
                ) : (
                  <>
                    <button className="auth-local-otp-request" type="button" onClick={requestLocalOtp} disabled={busy}>
                      {busy ? "Please wait…" : otpRequested ? "Get a new local code" : "Get local test code"}
                    </button>
                    {otpRequested && <p className="auth-local-otp-note">Local-only code: <strong>{devCode}</strong>. No SMS was sent; this preview does not verify your account.</p>}
                    <label>
                      <span>6-digit local code</span>
                      <input
                        autoComplete="one-time-code"
                        inputMode="numeric"
                        maxLength={6}
                        required
                        value={otp}
                        onChange={(event) => setOtp(event.target.value.replace(/\D/g, ""))}
                        placeholder="Enter the local test code"
                      />
                    </label>
                  </>
                )}
                {mode === "register" && <p className="auth-field-note">Choose at least 10 characters. Your password is stored as a one-way hash.</p>}
                {error && <p className="auth-error" role="alert">{error}</p>}
                <button className="auth-primary-button" type="submit" disabled={busy || (mode === "login" && loginMethod === "local-otp" && !otpRequested)}>
                  {busy ? "Please wait…" : mode === "register" ? "Create account" : loginMethod === "local-otp" ? "Verify local OTP" : "Log in"}
                  {!busy && <span aria-hidden="true">→</span>}
                </button>
              </form>
        </div>
        <p className="auth-privacy-note">Rider Foods Partner <span>·</span> Secure password sign-in <span>·</span> Phone verification is pending</p>
      </section>
    </main>
  );
}
