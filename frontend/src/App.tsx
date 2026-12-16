import { useCallback, useEffect, useRef, useState } from "react";
import { Navigate, NavLink, Route, Routes, useLocation, useNavigate } from "react-router-dom";
import { api, money } from "./api";
import type { DashboardTab, JobAction, JobsFilter, PartnerJob, RiderProfile } from "./types";
import DashboardScreen from "./screens/DashboardScreen";
import DeliveriesScreen from "./screens/DeliveriesScreen";
import EarningsScreen from "./screens/EarningsScreen";
import ProfileScreen from "./screens/ProfileScreen";
import AuthScreen from "./screens/AuthScreen";
import AccountStatusScreen from "./screens/AccountStatusScreen";
import CustomerPortal from "./screens/CustomerPortal";
import AdminPortal from "./screens/AdminPortal";

type JobsByFilter = Record<JobsFilter, PartnerJob[]>;
type AuthStatus = "loading" | "signed-out" | "pending-verification" | "signed-in";
type AuthAccount = {
  id: string;
  name: string;
  phone: string;
  role: "RIDER" | "CUSTOMER";
  registrationStatus: "PENDING_VERIFICATION" | "VERIFIED";
  identityStatus: "NOT_STARTED" | "VERIFIED";
  createdAt: string;
};
type AuthSession = {
  authenticated: boolean;
  account: AuthAccount | null;
  localPreview: boolean;
  localOtpEnabled: boolean;
};

const emptyJobs: JobsByFilter = { available: [], active: [], completed: [] };

function getAuthStatus(session: AuthSession): AuthStatus {
  if (!session.authenticated) return "signed-out";
  if (session.localPreview && session.account?.role === "RIDER") return "signed-in";
  return session.account?.role === "RIDER" &&
    session.account.registrationStatus === "VERIFIED" &&
    session.account.identityStatus === "VERIFIED"
    ? "signed-in"
    : "pending-verification";
}

function App() {
  const routerNavigate = useNavigate();
  const location = useLocation();
  const [authStatus, setAuthStatus] = useState<AuthStatus>("loading");
  const [account, setAccount] = useState<AuthAccount | null>(null);
  const [localPreview, setLocalPreview] = useState(false);
  const [localOtpEnabled, setLocalOtpEnabled] = useState(false);
  const [profile, setProfile] = useState<RiderProfile | null>(null);
  const [jobs, setJobs] = useState<JobsByFilter>(emptyJobs);
  const [deliveryFilter, setDeliveryFilter] = useState<JobsFilter>("available");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState("");
  const [error, setError] = useState("");
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [incomingOffer, setIncomingOffer] = useState<PartnerJob | null>(null);
  const [compactCards, setCompactCards] = useState(false);
  const [alertsEnabled, setAlertsEnabled] = useState(false);
  const [manualRefreshing, setManualRefreshing] = useState(false);
  const [payoutInfoOpen, setPayoutInfoOpen] = useState(false);
  const requestRef = useRef(0);
  const profileRef = useRef(profile);
  const alertsRef = useRef(alertsEnabled);
  const seenOffersRef = useRef<Set<string> | null>(null);
  profileRef.current = profile;
  alertsRef.current = alertsEnabled;

  const refresh = useCallback(async () => {
    const requestId = ++requestRef.current;
    try {
      const [nextProfile, available, active, completed] = await Promise.all([
        api<RiderProfile>("/api/rider/profile"),
        api<PartnerJob[]>("/api/rider/jobs?filter=available"),
        api<PartnerJob[]>("/api/rider/jobs?filter=active"),
        api<PartnerJob[]>("/api/rider/jobs?filter=completed"),
      ]);
      if (requestId !== requestRef.current) return null;
      const previousOfferIds = seenOffersRef.current;
      const newOffers = previousOfferIds === null
        ? (nextProfile.online ? available : [])
        : (nextProfile.online ? available.filter((job) => !previousOfferIds.has(job.id)) : []);
      if (newOffers.length) {
        setIncomingOffer((current) => current ?? newOffers[0]);
      }
      if (
        previousOfferIds &&
        nextProfile.online &&
        alertsRef.current &&
        typeof Notification !== "undefined" &&
        Notification.permission === "granted"
      ) {
        const newOfferCount = newOffers.length;
        if (newOfferCount > 0) {
          new Notification("New Rider Foods delivery orders", {
            body: `${newOfferCount} new ${newOfferCount === 1 ? "offer is" : "offers are"} available.`,
            icon: "/rider-icon.svg",
          });
        }
      }
      seenOffersRef.current = new Set(available.map((job) => job.id));
      setProfile(nextProfile);
      setJobs({ available, active, completed });
      setError("");
      return available;
    } catch (cause) {
      if (requestId === requestRef.current) {
        setError(cause instanceof Error ? cause.message : "Could not load your rider dashboard.");
      }
      return null;
    } finally {
      if (requestId === requestRef.current) setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    void api<AuthSession>("/api/auth/session").then((session) => {
      if (!active) return;
      setAccount(session.account);
      setLocalPreview(session.localPreview);
      setLocalOtpEnabled(session.localOtpEnabled);
      setAuthStatus(getAuthStatus(session));
      setLoading(false);
    }).catch((cause) => {
      if (!active) return;
      setError(cause instanceof Error ? cause.message : "Could not check your account.");
      setLocalPreview(false);
      setLocalOtpEnabled(false);
      setAuthStatus("signed-out");
      setLoading(false);
    });
    return () => { active = false; };
  }, []);

  useEffect(() => {
    if (authStatus !== "signed-in") return;
    void refresh();
    const intervalId = window.setInterval(() => {
      if (profileRef.current?.online) void refresh();
    }, 10_000);
    return () => window.clearInterval(intervalId);
  }, [authStatus, refresh]);

  useEffect(() => {
    if (location.pathname !== "/deliveries") return;
    const filter = new URLSearchParams(location.search).get("filter");
    setDeliveryFilter(filter === "active" || filter === "completed" ? filter : "available");
  }, [location.pathname, location.search]);

  async function changeAvailability() {
    if (!profile) return;
    setBusy("availability");
    setError("");
    try {
      await api<RiderProfile>("/api/rider/availability", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({ online: String(!profile.online) }),
      });
      await refresh();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not update your availability.");
    } finally {
      setBusy("");
    }
  }

  async function toggleOfferAlerts() {
    if (alertsEnabled) {
      setAlertsEnabled(false);
      return;
    }
    if (typeof Notification === "undefined") {
      setError("Browser notifications are not supported in this browser.");
      return;
    }
    try {
      const permission = Notification.permission === "granted"
        ? "granted"
        : await Notification.requestPermission();
      if (permission !== "granted") {
        setError("Allow browser notifications to turn on new-offer alerts.");
        return;
      }
      setAlertsEnabled(true);
      setError("");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not enable browser notifications.");
    }
  }

  async function refreshNow() {
    setManualRefreshing(true);
    await refresh();
    setManualRefreshing(false);
  }

  async function jobAction(job: PartnerJob, action: JobAction) {
    setBusy(job.id);
    setError("");
    try {
      if (action === "accept" || action === "decline") {
        await api<PartnerJob>(`/api/rider/jobs/${job.id}/${action}`, { method: "POST" });
      } else {
        await api<PartnerJob>(`/api/rider/jobs/${job.id}/status`, {
          method: "POST",
          headers: { "Content-Type": "application/x-www-form-urlencoded" },
          body: new URLSearchParams({ status: action === "pickup" ? "PICKED_UP" : "DELIVERED" }),
        });
      }
      const availableAfter = await refresh();
      if (action === "accept" || action === "decline") {
        setIncomingOffer((current) => current?.id === job.id
          ? availableAfter?.find((offer) => offer.id !== job.id) ?? null
          : current);
      }
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "That delivery could not be updated.");
    } finally {
      setBusy("");
    }
  }

  function navigate(nextTab: DashboardTab, filter?: JobsFilter) {
    if (filter) setDeliveryFilter(filter);
    const paths: Record<DashboardTab, string> = {
      home: "/home",
      orders: "/deliveries",
      earnings: "/earnings",
      profile: "/profile",
    };
    routerNavigate(nextTab === "orders" && filter ? `${paths.orders}?filter=${filter}` : paths[nextTab]);
  }

  async function restoreAuthSession() {
    setAuthStatus("loading");
    setLoading(true);
    try {
      const session = await api<AuthSession>("/api/auth/session");
      setAccount(session.account);
      setLocalPreview(session.localPreview);
      setLocalOtpEnabled(session.localOtpEnabled);
      setAuthStatus(getAuthStatus(session));
      setError("");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not check your account.");
      setLocalPreview(false);
      setLocalOtpEnabled(false);
      setAuthStatus("signed-out");
    } finally {
      setLoading(false);
    }
  }

  async function logout() {
    setBusy("logout");
    try {
      await api("/api/auth/logout", { method: "POST" });
      requestRef.current++;
      setProfile(null);
      setAccount(null);
      setLocalPreview(false);
      setJobs(emptyJobs);
      setIncomingOffer(null);
      setAlertsEnabled(false);
      setCompactCards(false);
      setError("");
      setAuthStatus("signed-out");
      routerNavigate("/login", { replace: true });
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not sign out.");
    } finally {
      setBusy("");
    }
  }

  const currentOffers = profile?.online ? jobs.available : [];
  const notificationJobs = [...jobs.active, ...currentOffers].slice(0, 4);

  if (location.pathname === "/" || location.pathname === "/apps") {
    return <PortalLanding />;
  }
  if (location.pathname.startsWith("/customer")) {
    return <CustomerPortal />;
  }
  if (location.pathname.startsWith("/admin")) {
    return <AdminPortal />;
  }

  if (authStatus === "loading") {
    return <div className="app-loading auth-loading"><span className="loading-spinner" /><strong>Checking your account…</strong><small>Connecting securely to Rider Foods</small></div>;
  }
  if (authStatus === "signed-out") {
    return <>
      <Routes>
        <Route path="/register" element={<AuthScreen initialMode="register" localOtpEnabled={localOtpEnabled} onModeChange={(mode) => routerNavigate(mode === "register" ? "/register" : "/login")} onAuthenticated={restoreAuthSession} />} />
        <Route path="/login" element={<AuthScreen initialMode="login" localOtpEnabled={localOtpEnabled} onModeChange={(mode) => routerNavigate(mode === "register" ? "/register" : "/login")} onAuthenticated={restoreAuthSession} />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
      {error && <div className="auth-global-error" role="alert">{error}</div>}
    </>;
  }
  if (authStatus === "pending-verification") {
    return <>
      {account && <AccountStatusScreen account={account} busy={busy === "logout"} error={error} onLogout={logout} />}
      {!account && <div className="app-loading app-load-error"><span>!</span><strong>We couldn't load your account details.</strong><button type="button" onClick={() => { setLoading(true); void restoreAuthSession(); }}>Try again</button></div>}
    </>;
  }

  return (
    <div className={`app-shell ${compactCards ? "compact-cards" : ""}`}>
      <header className="topbar">
        <NavLink className="brand" to="/home" aria-label="Rider Foods dashboard">
          <span className="brand-mark">r<span>.</span></span>
          <span>rider<span className="brand-light">partner</span></span>
        </NavLink>
        <div className="topbar-center"><span className="location-symbol">⌖</span><span><small>YOUR DELIVERY ZONE</small><strong>{profile?.area ?? "Loading zone…"}</strong></span></div>
        <div className="topbar-right">
          <span className={`demo-pill ${localPreview ? "local-preview-pill" : ""}`}><i /> {localPreview ? "LOCAL PREVIEW" : "RIDER FOODS ORDERS"}</span>
          <NavLink className="ecosystem-link" to="/apps">Apps</NavLink>
          <button type="button" className={`refresh-button ${manualRefreshing ? "spinning" : ""}`} onClick={refreshNow} disabled={manualRefreshing} aria-label="Refresh delivery feed" title="Refresh delivery feed">↻</button>
          <button type="button" className="notification-button" onClick={() => setNotificationsOpen(true)} aria-label="Open notifications">
            ♧<span className="notification-dot" />
          </button>
          <button type="button" className="avatar" onClick={() => navigate("profile")} aria-label="Open profile">
            {profile?.name.split(" ").map((part) => part[0]).join("").slice(0, 2) ?? "RF"}
          </button>
        </div>
      </header>

      <main>
        {error && <div className="error-banner" role="alert"><span>{error}</span><button type="button" onClick={() => setError("")} aria-label="Dismiss error">×</button></div>}
        {loading && !profile ? (
          <div className="app-loading"><span className="loading-spinner" /><strong>Getting your rider dashboard ready…</strong><small>Connecting to Rider Foods order dispatch</small></div>
        ) : !profile ? (
          <div className="app-loading app-load-error"><span>!</span><strong>We couldn't load your rider dashboard.</strong><button type="button" onClick={() => { setLoading(true); void refresh(); }}>Try again</button></div>
        ) : (
          <Routes>
            <Route path="/home" element={
              <DashboardScreen
                profile={profile}
                offers={currentOffers}
                activeJobs={jobs.active}
                busy={busy}
                localPreview={localPreview}
                onToggleOnline={changeAvailability}
                onJobAction={jobAction}
                onNavigate={navigate}
              />
            } />
            <Route path="/deliveries" element={
              <DeliveriesScreen
                jobs={deliveryFilter === "available" ? currentOffers : jobs[deliveryFilter]}
                filter={deliveryFilter}
                online={profile.online}
                loading={loading}
                busy={busy}
                onFilterChange={(filter) => {
                  setDeliveryFilter(filter);
                  routerNavigate(`/deliveries?filter=${filter}`);
                }}
                onJobAction={jobAction}
              />
            } />
            <Route path="/earnings" element={<EarningsScreen profile={profile} completedJobs={jobs.completed} loading={loading} onShowPayoutInfo={() => setPayoutInfoOpen(true)} />} />
            <Route path="/profile" element={<ProfileScreen profile={profile} alertsEnabled={alertsEnabled} onAlertsChange={toggleOfferAlerts} compactCards={compactCards} onCompactChange={() => setCompactCards((value) => !value)} onLogout={logout} />} />
            <Route path="/" element={<Navigate to="/home" replace />} />
            <Route path="*" element={<Navigate to="/home" replace />} />
          </Routes>
        )}
      </main>

      <nav className="bottom-nav" aria-label="Main navigation">
        <NavLink to="/home" className={({ isActive }) => isActive ? "nav-active" : ""}><span>⌂</span>Home</NavLink>
        <NavLink to="/deliveries?filter=available" className={({ isActive }) => isActive ? "nav-active" : ""}><span>▤</span>Deliveries</NavLink>
        <NavLink to="/earnings" className={({ isActive }) => isActive ? "nav-active" : ""}><span>₹</span>Earnings</NavLink>
        <NavLink to="/profile" className={({ isActive }) => isActive ? "nav-active" : ""}><span>◉</span>Profile</NavLink>
      </nav>

      {notificationsOpen && (
        <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) setNotificationsOpen(false); }}>
          <section className="notifications-dialog" role="dialog" aria-modal="true" aria-labelledby="notification-title">
            <div className="dialog-heading">
              <div><p className="section-kicker">RIDER UPDATES</p><h2 id="notification-title">Notifications</h2></div>
              <button type="button" className="dialog-close" onClick={() => setNotificationsOpen(false)} aria-label="Close notifications">×</button>
            </div>
            <div className="notifications-demo-note">Updates from Rider Foods customer-app orders. Browser push alerts are optional.</div>
            {notificationJobs.length ? notificationJobs.map((job) => (
              <button type="button" className="notification-row" key={job.id} onClick={() => { setNotificationsOpen(false); navigate("orders", job.status === "AVAILABLE" ? "available" : "active"); }}>
                <span className={`earning-platform ${job.platform.toLowerCase().replaceAll(" ", "-")}`}>{job.platform === "Rider Foods" ? "r." : job.platform === "Swiggy" ? "S" : "Z"}</span>
                <div><strong>{job.status === "AVAILABLE" ? "New delivery offer" : "Delivery in progress"}</strong><small>{job.restaurant} · Order #{job.id.slice(-5)}</small></div>
                <span className="notification-status">{job.status === "AVAILABLE" ? "NEW" : "ACTIVE"}</span>
              </button>
            )) : <div className="notification-empty">No active order updates. New customer-app orders appear here while you are online.</div>}
            <button type="button" className="notification-footer-button" onClick={() => { setNotificationsOpen(false); navigate("orders", "available"); }}>See delivery offers →</button>
          </section>
        </div>
      )}
      {incomingOffer && profile?.online && (
        <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) setIncomingOffer(null); }}>
          <section className="incoming-offer-dialog" role="dialog" aria-modal="true" aria-labelledby="incoming-offer-title">
            <div className="dialog-heading">
              <div><p className="incoming-offer-eyebrow">NEW RIDER FOODS ORDER</p><h2 className="incoming-offer-title" id="incoming-offer-title">Delivery offer</h2></div>
              <button type="button" className="dialog-close" onClick={() => setIncomingOffer(null)} aria-label="Dismiss delivery offer">×</button>
            </div>
            <p className="incoming-offer-restaurant">{incomingOffer.restaurant} · Order #{incomingOffer.id.slice(-5)}</p>
            <div className="incoming-offer-route">
              <div><span>PICK UP</span><strong>{incomingOffer.pickupAddress}</strong></div>
              <div><span>DROP OFF · {incomingOffer.customer}</span><strong>{incomingOffer.dropAddress}</strong></div>
            </div>
            <div className="incoming-offer-meta"><span>{incomingOffer.distanceKm.toFixed(1)} km · about {incomingOffer.estimatedMinutes} min</span><strong>{money(incomingOffer.payout)}</strong></div>
            <div className="incoming-offer-actions">
              <button type="button" className="incoming-offer-skip" disabled={busy === incomingOffer.id} onClick={() => void jobAction(incomingOffer, "decline")}>Skip</button>
              <button type="button" className="incoming-offer-accept" disabled={busy === incomingOffer.id} onClick={() => void jobAction(incomingOffer, "accept")}>{busy === incomingOffer.id ? "Please wait…" : "Accept delivery"}</button>
            </div>
            <button type="button" className="incoming-offer-dismiss" onClick={() => setIncomingOffer(null)}>Not now</button>
          </section>
        </div>
      )}
      {payoutInfoOpen && (
        <div className="modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) setPayoutInfoOpen(false); }}>
          <section className="notifications-dialog payout-dialog" role="dialog" aria-modal="true" aria-labelledby="payout-dialog-title">
            <div className="dialog-heading">
              <div><p className="section-kicker">PAYOUT SETUP</p><h2 id="payout-dialog-title">Connect a real partner account</h2></div>
              <button type="button" className="dialog-close" onClick={() => setPayoutInfoOpen(false)} aria-label="Close payout information">×</button>
            </div>
            <p className="payout-dialog-copy">This prototype calculates earnings from sample deliveries only. To display bank details, payout schedules, or withdrawal actions, Rider Foods needs an authorized settlement integration with the delivery platform.</p>
            <div className="payout-requirements"><strong>Needed for production</strong><span>Approved platform partner access</span><span>Secure rider identity and bank verification</span><span>Settlement and payout status APIs</span></div>
            <button type="button" className="notification-footer-button" onClick={() => setPayoutInfoOpen(false)}>Got it</button>
          </section>
        </div>
      )}
    </div>
  );
}

function PortalLanding() {
  return (
    <main className="portal-selector">
      <header><NavLink className="portal-brand" to="/apps"><span>r.</span> Rider Foods</NavLink><span className="demo-pill"><i /> PREVIEW ECOSYSTEM</span></header>
      <section className="portal-selector-hero"><p className="portal-kicker">ONE COMMUNITY · THREE EXPERIENCES</p><h1>Good food moves<br />with good people.</h1><p>Choose your Rider Foods experience. These local demo portals share one Java API.</p></section>
      <section className="portal-selector-grid" aria-label="Choose an application">
        <NavLink to="/customer" className="portal-choice customer-choice"><span className="portal-choice-art">🍲</span><small>FOR THE NEIGHBOURHOOD</small><h2>Customer</h2><p>Find nearby restaurants, explore menus, place a demo order, and track delivery.</p><span className="portal-choice-link">Explore food <b>→</b></span></NavLink>
        <NavLink to="/home" className="portal-choice rider-choice"><span className="portal-choice-art">🛵</span><small>FOR THE DELIVERY CREW</small><h2>Rider partner</h2><p>Go online, review delivery offers, manage active jobs, and see earnings.</p><span className="portal-choice-link">Open rider app <b>→</b></span></NavLink>
        <NavLink to="/admin" className="portal-choice admin-choice"><span className="portal-choice-art">📊</span><small>FOR OPERATIONS</small><h2>Admin</h2><p>Monitor sample orders, manage restaurants, review riders, and browse reports.</p><span className="portal-choice-link">Manage operations <b>→</b></span></NavLink>
      </section>
      <p className="portal-selector-foot">Rider Foods customer orders · third-party platform feeds require approved partner access</p>
    </main>
  );
}

export default App;
