import { useEffect, useMemo, useState } from "react";
import type { FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { api, money } from "../api";

type MenuItem = { id: string; name: string; description: string; price: number; available: boolean };
type Restaurant = {
  id: string; name: string; cuisine: string; area: string; rating: number; deliveryMinutes: number;
  deliveryFee: number; offer: string; emoji: string; open: boolean; menu: MenuItem[];
};
type FoodOrder = {
  id: string; customer: string; restaurant: string; items: string; address: string;
  total: number; status: string; placedAt: string;
};
type CustomerSession = { authenticated: boolean; name?: string };

function CustomerPortal() {
  const location = useLocation();
  const navigate = useNavigate();
  const [restaurants, setRestaurants] = useState<Restaurant[]>([]);
  const [orders, setOrders] = useState<FoodOrder[]>([]);
  const [customer, setCustomer] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [mode, setMode] = useState<"login" | "register">("login");
  const [authStep, setAuthStep] = useState<"phone" | "code">("phone");
  const [name, setName] = useState("");
  const [phone, setPhone] = useState("");
  const [code, setCode] = useState("");
  const [demoCode, setDemoCode] = useState("");
  const [selectedRestaurant, setSelectedRestaurant] = useState<Restaurant | null>(null);
  const [cart, setCart] = useState<Record<string, number>>({});
  const [address, setAddress] = useState("");
  const [checkoutOpen, setCheckoutOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [search, setSearch] = useState("");

  useEffect(() => {
    let active = true;
    Promise.all([
      api<Restaurant[]>("/api/customer/restaurants"),
      api<CustomerSession>("/api/customer/auth/session"),
    ]).then(async ([nextRestaurants, session]) => {
      if (!active) return;
      setRestaurants(nextRestaurants);
      if (session.authenticated && session.name) {
        setCustomer(session.name);
        const nextOrders = await api<FoodOrder[]>("/api/customer/orders");
        if (active) setOrders(nextOrders);
      }
    }).catch((cause) => {
      if (active) setError(cause instanceof Error ? cause.message : "Could not connect to the food marketplace.");
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, []);

  const cartItems = useMemo(() => selectedRestaurant?.menu
    .filter((item) => (cart[item.id] ?? 0) > 0)
    .map((item) => ({ ...item, quantity: cart[item.id] })) ?? [], [cart, selectedRestaurant]);
  const subtotal = cartItems.reduce((sum, item) => sum + item.price * item.quantity, 0);
  const visibleRestaurants = restaurants.filter((restaurant) => {
    const query = search.trim().toLowerCase();
    return !query || `${restaurant.name} ${restaurant.cuisine} ${restaurant.area}`.toLowerCase().includes(query);
  });
  const isOrdersPage = location.pathname.startsWith("/customer/orders");

  useEffect(() => {
    if (!customer || !isOrdersPage) return;
    const intervalId = window.setInterval(() => {
      void api<FoodOrder[]>("/api/customer/orders").then(setOrders).catch((cause) => {
        setError(cause instanceof Error ? cause.message : "Could not refresh order tracking.");
      });
    }, 15_000);
    return () => window.clearInterval(intervalId);
  }, [customer, isOrdersPage]);

  async function requestCode(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const result = await api<{ demoCode: string }>("/api/customer/auth/request-code", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({ phone, intent: mode, name }),
      });
      setDemoCode(result.demoCode);
      setAuthStep("code");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not request a verification code.");
    } finally {
      setBusy(false);
    }
  }

  async function verifyCode(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError("");
    try {
      const session = await api<CustomerSession>("/api/customer/auth/verify-code", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({ phone, intent: mode, code }),
      });
      setCustomer(session.name ?? name);
      setDemoCode("");
      setAuthStep("phone");
      setOrders(await api<FoodOrder[]>("/api/customer/orders"));
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not verify your demo code.");
    } finally {
      setBusy(false);
    }
  }

  async function placeOrder(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!selectedRestaurant || !cartItems.length) return;
    setBusy(true);
    setError("");
    try {
      const items = cartItems.map((item) => `${item.id}:${item.quantity}`).join(",");
      const order = await api<FoodOrder>("/api/customer/orders", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({ address, restaurantId: selectedRestaurant.id, items }),
      });
      setOrders((previous) => [order, ...previous]);
      setCart({});
      setCheckoutOpen(false);
      setSelectedRestaurant(null);
      setAddress("");
      navigate("/customer/orders");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Your order could not be placed.");
    } finally {
      setBusy(false);
    }
  }

  async function logout() {
    try {
      await api("/api/customer/auth/logout", { method: "POST" });
      setCustomer("");
      setOrders([]);
      navigate("/customer");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not sign out.");
    }
  }

  if (!customer && !loading) {
    return (
      <div className="customer-auth-page">
        <Link className="portal-brand" to="/apps"><span>r.</span> Rider Foods</Link>
        <form className="customer-auth-card" onSubmit={authStep === "phone" ? requestCode : verifyCode}>
          <p className="portal-kicker">GOOD FOOD, GOOD MOOD</p>
          <h1>{mode === "register" ? "Join the table." : "Welcome back."}</h1>
          <p className="portal-muted">Discover neighbourhood favourites and get them delivered fresh.</p>
          <div className="demo-notice">DEMO CUSTOMER APP · OTP is simulated; use fictional details.</div>
          {error && <div className="portal-error" role="alert">{error}</div>}
          {authStep === "phone" ? <>
            <div className="portal-auth-tabs">
              <button type="button" className={mode === "register" ? "selected" : ""} onClick={() => setMode("register")}>Create account</button>
              <button type="button" className={mode === "login" ? "selected" : ""} onClick={() => setMode("login")}>Log in</button>
            </div>
            {mode === "register" && <label className="portal-field">Your name<input required value={name} onChange={(event) => setName(event.target.value)} placeholder="e.g. Ananya Rao" autoComplete="name" /></label>}
            <label className="portal-field">Mobile number<input required value={phone} onChange={(event) => setPhone(event.target.value)} placeholder="10-digit demo number" inputMode="tel" autoComplete="tel" /></label>
            <button className="portal-primary wide" type="submit" disabled={busy}>{busy ? "Please wait…" : "Continue with mobile →"}</button>
          </> : <>
            <p className="demo-code">Your demo verification code: <strong>{demoCode}</strong></p>
            <label className="portal-field">6-digit code<input required value={code} onChange={(event) => setCode(event.target.value)} placeholder="Enter code" inputMode="numeric" autoComplete="one-time-code" /></label>
            <button className="portal-primary wide" type="submit" disabled={busy}>{busy ? "Verifying…" : "Verify & continue"}</button>
            <button className="portal-text-button" type="button" onClick={() => setAuthStep("phone")}>← Change mobile number</button>
          </>}
          <p className="portal-auth-foot">Already tried the sample? Demo login: <strong>9876543210</strong></p>
        </form>
      </div>
    );
  }

  return (
    <div className="customer-app">
      <header className="customer-header">
        <Link className="portal-brand" to="/customer"><span>r.</span> Rider Foods</Link>
        <div className="customer-location"><small>DELIVERING TO</small><strong>⌖ Indiranagar, Bengaluru</strong></div>
        <nav className="customer-actions" aria-label="Customer navigation">
          <Link className={!isOrdersPage ? "current" : ""} to="/customer">Discover</Link>
          <Link className={isOrdersPage ? "current" : ""} to="/customer/orders">My orders{orders.length > 0 && <span className="nav-count">{orders.length}</span>}</Link>
          <Link to="/apps">Apps</Link>
          <button type="button" className="customer-user" onClick={logout} title="Sign out">{customer.split(" ").map((part) => part[0]).join("").slice(0, 2)} · Sign out</button>
        </nav>
      </header>
      <main className="customer-main">
        {error && <div className="portal-error" role="alert">{error}</div>}
        {isOrdersPage ? (
          <section className="orders-page">
            <div className="portal-heading"><div><p className="portal-kicker">YOUR FOOD JOURNEY</p><h1>My orders</h1><p className="portal-muted">Follow a delivery or revisit something delicious.</p></div><Link className="portal-primary" to="/customer">Explore restaurants</Link></div>
            {orders.length ? <div className="customer-order-list">{orders.map((order) => <article className="customer-order-card" key={order.id}>
              <div className="customer-order-top"><div><span className="order-id">{order.id}</span><h2>{order.restaurant}</h2><p>{order.items}</p></div><span className={`order-status ${order.status.toLowerCase()}`}>{order.status.replaceAll("_", " ")}</span></div>
              <div className="customer-order-bottom"><span>⌖ {order.address}</span><strong>{money(order.total)}</strong><small>{order.placedAt}</small></div>
              <div className="tracking-steps">{["CONFIRMED", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED"].map((step) => <span className={["CANCELLED"].includes(order.status) ? "" : ["CONFIRMED", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED"].indexOf(step) <= ["CONFIRMED", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED"].indexOf(order.status) ? "done" : ""} key={step}>{step.replaceAll("_", " ")}</span>)}</div>
            </article>)}</div> : <div className="portal-empty"><span>🍽️</span><strong>Your next favourite is waiting.</strong><p>Place your first order and it will appear here.</p><Link className="portal-primary" to="/customer">Browse restaurants</Link></div>}
          </section>
        ) : (
          <>
            <section className="customer-hero">
              <div><p className="portal-kicker">A LITTLE JOY, DELIVERED</p><h1>Something lovely<br />is on the menu.</h1><p>Neighbourhood favourites, made fresh and brought to your door.</p></div>
              <div className="hero-food-art" aria-hidden="true"><span>🍜</span><i>✦</i><b>✧</b></div>
              <div className="hero-delivery-chip">✦ &nbsp; Fresh picks near you</div>
            </section>
            <section className="restaurant-section">
              <div className="portal-heading"><div><p className="portal-kicker">MADE FOR YOUR NEIGHBOURHOOD</p><h2>Restaurants near you</h2></div><label className="restaurant-search"><span>⌕</span><input value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search restaurants or cuisine" /></label></div>
              {loading ? <div className="portal-loading">Finding the good stuff…</div> : <div className="restaurant-grid">{visibleRestaurants.map((restaurant) => <button type="button" className={`restaurant-card ${!restaurant.open ? "closed" : ""}`} key={restaurant.id} onClick={() => { if (!restaurant.open) return; if (selectedRestaurant?.id !== restaurant.id) setCart({}); setSelectedRestaurant(restaurant); }}>
                <div className="restaurant-art"><span>{restaurant.emoji}</span><small>{restaurant.offer}</small><i>★ {restaurant.rating}</i></div>
                <div className="restaurant-card-info"><div><h3>{restaurant.name}</h3><span>{restaurant.cuisine}</span></div><strong>{restaurant.deliveryMinutes}–{restaurant.deliveryMinutes + 10} min</strong></div>
                <div className="restaurant-meta"><span>⌖ {restaurant.area}</span><span>{restaurant.open ? `Delivery ${money(restaurant.deliveryFee)}` : "Currently closed"}</span></div>
              </button>)}</div>}
              {!visibleRestaurants.length && <div className="portal-empty compact"><strong>No restaurants match that search.</strong><p>Try another restaurant or cuisine.</p></div>}
            </section>
          </>
        )}
      </main>
      {selectedRestaurant && (
        <div className="portal-modal-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) setSelectedRestaurant(null); }}>
          <section className="menu-dialog" role="dialog" aria-modal="true" aria-labelledby="menu-title">
            <div className="menu-dialog-heading"><div><p className="portal-kicker">{selectedRestaurant.cuisine} · {selectedRestaurant.area}</p><h2 id="menu-title">{selectedRestaurant.name}</h2></div><button type="button" onClick={() => setSelectedRestaurant(null)} aria-label="Close menu">×</button></div>
            <div className="menu-list">{selectedRestaurant.menu.map((item) => <article className="menu-item" key={item.id}><div><strong>{item.name}</strong><p>{item.description}</p><b>{money(item.price)}</b></div><button type="button" className="add-item" disabled={!item.available} onClick={() => setCart((previous) => ({ ...previous, [item.id]: (previous[item.id] ?? 0) + 1 }))}>{cart[item.id] ? `− ${cart[item.id]} +` : "ADD +"}</button></article>)}</div>
            <div className="menu-cart-footer"><span>{cartItems.reduce((sum, item) => sum + item.quantity, 0)} items · {money(subtotal + selectedRestaurant.deliveryFee + 5)}</span><button type="button" className="portal-primary" disabled={!cartItems.length} onClick={() => setCheckoutOpen(true)}>View cart & checkout →</button></div>
          </section>
        </div>
      )}
      {checkoutOpen && selectedRestaurant && (
        <div className="portal-modal-backdrop top-modal" onMouseDown={(event) => { if (event.target === event.currentTarget) setCheckoutOpen(false); }}>
          <form className="checkout-dialog" onSubmit={placeOrder}>
            <div className="menu-dialog-heading"><div><p className="portal-kicker">ALMOST THERE</p><h2>Delivery details</h2></div><button type="button" onClick={() => setCheckoutOpen(false)} aria-label="Close checkout">×</button></div>
            <label className="portal-field">Delivery address<textarea required value={address} onChange={(event) => setAddress(event.target.value)} placeholder="House / flat, street, area" rows={3} /></label>
            <div className="checkout-summary"><span>{selectedRestaurant.name} · {cartItems.reduce((sum, item) => sum + item.quantity, 0)} items</span><span>Items <strong>{money(subtotal)}</strong></span><span>Delivery & packing <strong>{money(selectedRestaurant.deliveryFee + 5)}</strong></span><span className="checkout-total">Total <strong>{money(subtotal + selectedRestaurant.deliveryFee + 5)}</strong></span></div>
            <button className="portal-primary wide" type="submit" disabled={busy}>{busy ? "Placing your order…" : "Place demo order"}</button>
          </form>
        </div>
      )}
    </div>
  );
}

export default CustomerPortal;
