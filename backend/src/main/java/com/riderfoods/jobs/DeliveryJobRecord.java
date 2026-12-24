package com.riderfoods.jobs;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;

@Entity
@Table(name = "delivery_jobs")
public class DeliveryJobRecord {
    @Id
    @Column(length = 80, nullable = false, updatable = false)
    private String id;

    @Column(length = 24, nullable = false)
    private String platform;

    @Column(length = 120, nullable = false)
    private String restaurant;

    @Column(length = 80, nullable = false)
    private String customer;

    @Column(name = "pickup_address", length = 180, nullable = false)
    private String pickupAddress;

    @Column(name = "drop_address", length = 180, nullable = false)
    private String dropAddress;

    @Column(length = 500, nullable = false)
    private String items;

    @Column(name = "distance_km", nullable = false)
    private double distanceKm;

    @Column(name = "estimated_minutes", nullable = false)
    private int estimatedMinutes;

    @Column(nullable = false)
    private int payout;

    @Column(length = 16, nullable = false)
    private String status;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(name = "assigned_rider_id", length = 36)
    private String assignedRiderId;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected DeliveryJobRecord() {}

    public DeliveryJobRecord(PartnerJob job) {
        id = job.getId();
        platform = job.getPlatform();
        restaurant = job.getRestaurant();
        customer = job.getCustomer();
        pickupAddress = job.getPickupAddress();
        dropAddress = job.getDropAddress();
        items = job.getItems();
        distanceKm = job.getDistanceKm();
        estimatedMinutes = job.getEstimatedMinutes();
        payout = job.getPayout();
        status = job.getStatus();
        receivedAt = Instant.parse(job.getReceivedAt());
    }

    public String getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }

    public String getPlatform() { return platform; }
    public String getRestaurant() { return restaurant; }
    public String getCustomer() { return customer; }
    public String getPickupAddress() { return pickupAddress; }
    public String getDropAddress() { return dropAddress; }
    public String getItems() { return items; }
    public Instant getReceivedAt() { return receivedAt; }

    public int getPayout() {
        return payout;
    }

    public String getAssignedRiderId() {
        return assignedRiderId;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void assignTo(String riderId) {
        assignedRiderId = riderId;
        status = "ASSIGNED";
    }

    public void setStatus(String status) {
        this.status = status;
        completedAt = "DELIVERED".equals(status) ? Instant.now() : null;
        if ("AVAILABLE".equals(status)) assignedRiderId = null;
    }

    public PartnerJob toPartnerJob() {
        return new PartnerJob(id, platform, restaurant, customer, pickupAddress, dropAddress, items, distanceKm,
            estimatedMinutes, payout, status, receivedAt.toString());
    }
}
