package com.riderfoods.rider;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "rider_availability")
public class RiderAvailability {
    @Id
    @Column(name = "rider_id", length = 36, nullable = false)
    private String riderId;

    @Column(nullable = false)
    private boolean online;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected RiderAvailability() {}

    public RiderAvailability(String riderId, boolean online) {
        this.riderId = riderId;
        this.online = online;
        this.updatedAt = Instant.now();
    }

    public boolean isOnline() {
        return online;
    }

    public void setOnline(boolean online) {
        this.online = online;
        updatedAt = Instant.now();
    }
}
