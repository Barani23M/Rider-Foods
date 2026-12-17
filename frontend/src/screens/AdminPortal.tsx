import { useCallback, useEffect, useState } from "react";
import { Link, NavLink, useLocation } from "react-router-dom";
import { api, money } from "../api";

type Restaurant = { id: string; name: string; cuisine: string; area: string; rating: number; open: boolean; deliveryMinutes: number };
type FoodOrder = { id: string; customer: string; restaurant: string; items: string; address: string; total: number; status: string; placedAt: string };
type Rider = { id: string; name: string; area: string; status: string; rating: number; deliveries: number };
type Customer = { id: string; name: string; area: string; orders: number; joined: string };
type AdminData = {
  restaurants: Restaurant[];
  orders: FoodOrder[];
  riders: Rider[];
  customers: Customer[];
  metrics: { activeOrders: number; revenue: number; restaurants: number; ridersOnline: number; customers: number };
  report: { today: number; yesterday: number; weekOrders: number; completionRate: number };
};

const menu = [
  { path: "/admin", label: "Overview", icon: "⌂" },
  { path: "/admin/orders", label: "Orders", icon: "▤" },
  { path: "/admin/restaurants", label: "Restaurants", icon: "⌂" },
  { path: "/admin/riders", label: "Delivery riders", icon: "♧" },
  { path: "/admin/customers", label: "Customers", icon: "◉" },
  { path: "/admin/payments", label: "Payments", icon: "₹" },
  { path: "/admin/reports", label: "Reports", icon: "▥" },
];

function AdminPortal() {
  const location = useLocation();
  const [data, setData] = useState<AdminData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  const refresh = useCallback(async () => {
    try {
      setData(await api<AdminData>("/api/admin/overview"));
      setError("");
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not load the admin dashboard.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { void refresh(); }, [refresh]);

  async function setAvailability(restaurant: Restaurant) {
    try {
      await api<Restaurant>(`/api/admin/restaurants/${restaurant.id}/availability`, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({ open: String(!restaurant.open) }),
      });
      await refresh();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not update restaurant availability.");
    }
  }

  async function setOrderStatus(order: FoodOrder, status: string) {
    try {
      await api<FoodOrder>(`/api/admin/orders/${order.id}/status`, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({ status }),
      });
      await refresh();
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : "Could not update order status.");
    }
  }

  const path = location.pathname;
  const activeSection = menu.find((item) => item.path === path)?.label ?? "Overview";
  if (loading) return <div className="portal-loading admin-loading">Loading your operations dashboard…</div>;

  return (
    <div className="admin-app">
      <aside className="admin-sidebar">
        <Link className="portal-brand admin-brand" to="/apps"><span>r.</span> Rider Foods</Link>
        <div className="admin-workspace"><span className="workspace-avatar">RF</span><span><strong>Rider Foods</strong><small>Operations workspace</small></span><i>⌄</i></div>
        <p className="sidebar-label">WORKSPACE</p>
        <nav className="admin-nav" aria-label="Admin navigation">{menu.map((item) => <NavLink end={item.path === "/admin"} key={item.path} to={item.path} className={({ isActive }) => isActive ? "active" : ""}><span>{item.icon}</span>{item.label}{item.path === "/admin/orders" && data && <i>{data.metrics.activeOrders}</i>}</NavLink>)}</nav>
        <div className="admin-sidebar-foot"><span className="admin-avatar">OP</span><span><strong>Operations admin</strong><small>Demo workspace</small></span><Link to="/apps" aria-label="Switch application">↗</Link></div>
      </aside>
      <main className="admin-main">
        <header className="admin-topbar"><div><span className="admin-mobile-brand">r. <strong>Rider Foods</strong></span><small>OPERATIONS / {activeSection.toUpperCase()}</small></div><div><span className="admin-live"><i /> DEMO DATA</span><button type="button" className="admin-refresh" onClick={() => void refresh()}>↻ Refresh</button></div></header>
        {error && <div className="portal-error" role="alert">{error}</div>}
        {!data ? <div className="portal-empty"><strong>Dashboard unavailable</strong><button className="portal-primary" onClick={() => void refresh()}>Try again</button></div> : <section className="admin-content">
          {path === "/admin" && <Overview data={data} />}
          {path === "/admin/orders" && <Orders data={data} onStatus={setOrderStatus} />}
          {path === "/admin/restaurants" && <Restaurants data={data} onAvailability={setAvailability} />}
          {path === "/admin/riders" && <Riders data={data} />}
          {path === "/admin/customers" && <Customers data={data} />}
          {path === "/admin/payments" && <Payments data={data} />}
          {path === "/admin/reports" && <Reports data={data} />}
          {!menu.some((item) => item.path === path) && <Overview data={data} />}
          <p className="admin-demo-disclaimer">Local preview only · sample metrics and rider/customer records are illustrative; admin actions have no production access controls.</p>
        </section>}
      </main>
    </div>
  );
}

function PageHeading({ kicker, title, subtitle }: { kicker: string; title: string; subtitle: string }) {
  return <div className="admin-page-heading"><div><p className="portal-kicker">{kicker}</p><h1>{title}</h1><p>{subtitle}</p></div><span className="admin-date">⌖ &nbsp; Bengaluru · Demo</span></div>;
}

function Overview({ data }: { data: AdminData }) {
  return <>
    <PageHeading kicker={new Intl.DateTimeFormat("en-IN", { weekday: "long", day: "2-digit", month: "long" }).format(new Date()).toUpperCase()} title="Good afternoon, team." subtitle="Here’s how your delivery network is doing today." />
    <div className="admin-metrics">
      <Metric icon="▤" label="Active orders" value={String(data.metrics.activeOrders)} foot="+8% vs yesterday" tone="orange" />
      <Metric icon="₹" label="Gross order value" value={money(data.metrics.revenue)} foot="Today · demo orders" tone="green" />
      <Metric icon="♧" label="Riders online" value={`${data.metrics.ridersOnline}`} foot="Across 3 delivery zones" tone="purple" />
      <Metric icon="⌂" label="Restaurants" value={String(data.metrics.restaurants)} foot="1 currently closed" tone="yellow" />
    </div>
    <div className="admin-overview-grid">
      <section className="admin-panel"><PanelHeading title="Live order queue" link="/admin/orders" /><OrderRows orders={data.orders.slice(0, 4)} /></section>
      <section className="admin-panel"><PanelHeading title="Restaurant status" link="/admin/restaurants" />{data.restaurants.slice(0, 4).map((restaurant) => <div className="restaurant-status-row" key={restaurant.id}><span className="restaurant-small-icon">🍴</span><span><strong>{restaurant.name}</strong><small>{restaurant.area}</small></span><i className={restaurant.open ? "open" : ""}>{restaurant.open ? "Open" : "Closed"}</i></div>)}</section>
    </div>
    <section className="admin-panel admin-rider-summary"><PanelHeading title="Rider network" link="/admin/riders" />{data.riders.map((rider) => <div className="rider-summary-row" key={rider.id}><span className="rider-initial">{rider.name.split(" ").map((part) => part[0]).join("")}</span><span><strong>{rider.name}</strong><small>{rider.area} · ★ {rider.rating}</small></span><i className={rider.status === "Online" ? "online" : ""}>{rider.status}</i><b>{rider.deliveries} deliveries</b></div>)}</section>
  </>;
}

function Metric({ icon, label, value, foot, tone }: { icon: string; label: string; value: string; foot: string; tone: string }) {
  return <article className="admin-metric-card"><span className={`metric-icon ${tone}`}>{icon}</span><small>{label}</small><strong>{value}</strong><em>↗ {foot}</em></article>;
}

function PanelHeading({ title, link }: { title: string; link: string }) {
  return <div className="admin-panel-heading"><h2>{title}</h2><Link to={link}>View all →</Link></div>;
}

function OrderRows({ orders }: { orders: FoodOrder[] }) {
  return <div className="admin-order-rows">{orders.map((order) => <div className="admin-order-row" key={order.id}><span className="order-food-icon">🍽️</span><span><strong>{order.restaurant}</strong><small>{order.id} · {order.customer}</small></span><span className={`admin-status ${order.status.toLowerCase()}`}>{order.status.replaceAll("_", " ")}</span><b>{money(order.total)}</b></div>)}</div>;
}

function Orders({ data, onStatus }: { data: AdminData; onStatus: (order: FoodOrder, status: string) => void }) {
  return <><PageHeading kicker="ORDER MANAGEMENT" title="Orders" subtitle="Monitor and update the order flow across your marketplace." /><section className="admin-panel table-panel"><div className="table-caption"><strong>{data.orders.length} orders</strong><span>Sample marketplace orders</span></div><div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>ORDER</th><th>CUSTOMER</th><th>RESTAURANT</th><th>TOTAL</th><th>PLACED</th><th>STATUS</th></tr></thead><tbody>{data.orders.map((order) => <tr key={order.id}><td><strong>{order.id}</strong><small>{order.items}</small></td><td>{order.customer}<small>{order.address}</small></td><td>{order.restaurant}</td><td>{money(order.total)}</td><td>{order.placedAt}</td><td><select aria-label={`Set status for ${order.id}`} value={order.status} onChange={(event) => onStatus(order, event.target.value)}>{["CONFIRMED", "PREPARING", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED"].map((status) => <option key={status} value={status}>{status.replaceAll("_", " ")}</option>)}</select></td></tr>)}</tbody></table></div></section></>;
}

function Restaurants({ data, onAvailability }: { data: AdminData; onAvailability: (restaurant: Restaurant) => void }) {
  return <><PageHeading kicker="PARTNER MANAGEMENT" title="Restaurants" subtitle="Manage restaurant visibility and availability in the marketplace." /><section className="admin-panel table-panel"><div className="table-caption"><strong>{data.restaurants.length} partners</strong><span>Availability updates immediately in the customer app</span></div><div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>RESTAURANT</th><th>CUISINE</th><th>AREA</th><th>RATING</th><th>ETA</th><th>STATUS</th><th>ACTION</th></tr></thead><tbody>{data.restaurants.map((restaurant) => <tr key={restaurant.id}><td><strong>🍴 {restaurant.name}</strong></td><td>{restaurant.cuisine}</td><td>{restaurant.area}</td><td>★ {restaurant.rating}</td><td>{restaurant.deliveryMinutes} min</td><td><span className={`table-status ${restaurant.open ? "open" : ""}`}>{restaurant.open ? "Open" : "Closed"}</span></td><td><button className="table-action" onClick={() => onAvailability(restaurant)}>{restaurant.open ? "Pause" : "Open"}</button></td></tr>)}</tbody></table></div></section></>;
}

function Riders({ data }: { data: AdminData }) {
  return <><PageHeading kicker="FLEET MANAGEMENT" title="Delivery riders" subtitle="Keep track of rider availability and delivery performance." /><div className="admin-metrics compact-metrics"><Metric icon="♧" label="Riders online" value={`${data.metrics.ridersOnline}`} foot="Across delivery zones" tone="green" /><Metric icon="★" label="Average rating" value="4.8" foot="Across active riders" tone="yellow" /></div><section className="admin-panel table-panel"><div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>RIDER</th><th>DELIVERY ZONE</th><th>STATUS</th><th>RATING</th><th>DELIVERIES</th></tr></thead><tbody>{data.riders.map((rider) => <tr key={rider.id}><td><strong>{rider.name}</strong><small>{rider.id}</small></td><td>{rider.area}</td><td><span className={`table-status ${rider.status === "Online" ? "open" : ""}`}>{rider.status}</span></td><td>★ {rider.rating}</td><td>{rider.deliveries}</td></tr>)}</tbody></table></div></section></>;
}

function Customers({ data }: { data: AdminData }) {
  return <><PageHeading kicker="CUSTOMER MANAGEMENT" title="Customers" subtitle="Understand your customer community and its activity." /><div className="admin-metrics compact-metrics"><Metric icon="◉" label="Registered customers" value={String(data.metrics.customers)} foot="Demo marketplace metric" tone="purple" /><Metric icon="▤" label="Sample profiles" value={String(data.customers.length)} foot="Visible in this preview" tone="orange" /></div><section className="admin-panel table-panel"><div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>CUSTOMER</th><th>AREA</th><th>ORDERS</th><th>JOINED</th></tr></thead><tbody>{data.customers.map((customer) => <tr key={customer.id}><td><strong>{customer.name}</strong><small>{customer.id}</small></td><td>{customer.area}</td><td>{customer.orders}</td><td>{customer.joined}</td></tr>)}</tbody></table></div></section></>;
}

function Payments({ data }: { data: AdminData }) {
  const total = data.orders.reduce((sum, order) => sum + order.total, 0);
  return <><PageHeading kicker="FINANCIAL OPERATIONS" title="Payments" subtitle="Review demo order values. No real money is charged or settled." /><div className="admin-metrics compact-metrics"><Metric icon="₹" label="Order value in sample feed" value={money(total)} foot="Not a payment settlement" tone="green" /><Metric icon="▤" label="Orders tracked" value={String(data.orders.length)} foot="In-memory demo records" tone="orange" /><Metric icon="↻" label="Payment provider" value="Not connected" foot="Integration required" tone="purple" /></div><section className="admin-panel table-panel"><div className="table-caption"><strong>Demo payment ledger</strong><span>Payment status is illustrative only</span></div><div className="admin-table-wrap"><table className="admin-table"><thead><tr><th>ORDER</th><th>CUSTOMER</th><th>RESTAURANT</th><th>ORDER VALUE</th><th>PAYMENT</th></tr></thead><tbody>{data.orders.map((order) => <tr key={order.id}><td><strong>{order.id}</strong></td><td>{order.customer}</td><td>{order.restaurant}</td><td>{money(order.total)}</td><td><span className="table-status open">Demo · unpaid</span></td></tr>)}</tbody></table></div></section></>;
}

function Reports({ data }: { data: AdminData }) {
  const bars = [data.report.yesterday, data.report.today, Math.round(data.report.today * .8), Math.round(data.report.today * 1.15), Math.round(data.report.today * .95), Math.round(data.report.today * 1.25), Math.round(data.report.today * .7)];
  const max = Math.max(...bars, 1);
  return <><PageHeading kicker="BUSINESS INTELLIGENCE" title="Reports" subtitle="A snapshot of order value and marketplace performance." /><div className="admin-metrics compact-metrics"><Metric icon="₹" label="Today's order value" value={money(data.report.today)} foot="Sample records only" tone="green" /><Metric icon="▤" label="Orders this week" value={String(data.report.weekOrders)} foot="Illustrative report metric" tone="orange" /><Metric icon="✓" label="Completion rate" value={`${data.report.completionRate}%`} foot="Demo performance metric" tone="purple" /></div><section className="admin-panel report-panel"><div className="admin-panel-heading"><h2>Order value · 7 day view</h2><span>DEMO ANALYTICS</span></div><div className="report-chart">{bars.map((amount, index) => <div className="report-bar-column" key={index}><strong>{money(amount)}</strong><i style={{ height: `${Math.max(10, amount / max * 100)}%` }} /><small>{["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"][index]}</small></div>)}</div><p className="report-note">Illustrative chart values for interface preview; connect production order and settlement data for accurate reporting.</p></section></>;
}

export default AdminPortal;
