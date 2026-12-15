package com.riderfoods.jobs;

import com.riderfoods.api.HttpSupport;

import java.time.Instant;

public final class PartnerJob {
    private final String id;
    private final String platform;
    private final String restaurant;
    private final String customer;
    private final String pickupAddress;
    private final String dropAddress;
    private final String items;
    private final double distanceKm;
    private final int estimatedMinutes;
    private final int payout;
    private final String receivedAt = Instant.now().toString();
    private String status;

    public PartnerJob(String id, String platform, String restaurant, String customer, String pickupAddress,
                      String dropAddress, String items, double distanceKm, int estimatedMinutes, int payout,
                      String status) {
        this.id = id;
        this.platform = platform;
        this.restaurant = restaurant;
        this.customer = customer;
        this.pickupAddress = pickupAddress;
        this.dropAddress = dropAddress;
        this.items = items;
        this.distanceKm = distanceKm;
        this.estimatedMinutes = estimatedMinutes;
        this.payout = payout;
        this.status = status;
    }

    public String getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }

    public int getPayout() {
        return payout;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String toJson() {
        return "{\"id\":\"" + HttpSupport.escape(id) + "\",\"platform\":\"" + HttpSupport.escape(platform)
            + "\",\"restaurant\":\"" + HttpSupport.escape(restaurant) + "\",\"customer\":\""
            + HttpSupport.escape(customer) + "\",\"pickupAddress\":\"" + HttpSupport.escape(pickupAddress)
            + "\",\"dropAddress\":\"" + HttpSupport.escape(dropAddress) + "\",\"items\":\""
            + HttpSupport.escape(items) + "\",\"distanceKm\":" + distanceKm + ",\"estimatedMinutes\":"
            + estimatedMinutes + ",\"payout\":" + payout + ",\"status\":\"" + HttpSupport.escape(status)
            + "\",\"receivedAt\":\"" + HttpSupport.escape(receivedAt) + "\"}";
    }
}
