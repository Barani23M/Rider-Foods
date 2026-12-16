export type JobStatus = "AVAILABLE" | "ASSIGNED" | "PICKED_UP" | "DELIVERED" | "DECLINED";

export type PartnerJob = {
  id: string;
  platform: "Rider Foods" | "Swiggy" | "Zomato";
  restaurant: string;
  customer: string;
  pickupAddress: string;
  dropAddress: string;
  items: string;
  distanceKm: number;
  estimatedMinutes: number;
  payout: number;
  status: JobStatus;
  receivedAt: string;
};

export type RiderProfile = {
  name: string;
  area: string;
  online: boolean;
  rating: number;
  totalDeliveries: number;
  earningsToday: number;
  deliveriesToday: number;
};

export type DashboardTab = "home" | "orders" | "earnings" | "profile";
export type JobsFilter = "available" | "active" | "completed";
export type JobAction = "accept" | "decline" | "pickup" | "deliver";
