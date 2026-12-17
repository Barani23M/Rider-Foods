package com.riderfoods.jobs;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rider_job_declines", uniqueConstraints = {
    @UniqueConstraint(name = "uk_rider_job_declines_job_rider", columnNames = {"job_id", "rider_id"})
})
public class RiderJobDecline {
    @Id
    @Column(length = 36, nullable = false, updatable = false)
    private String id = UUID.randomUUID().toString();

    @Column(name = "job_id", length = 80, nullable = false, updatable = false)
    private String jobId;

    @Column(name = "rider_id", length = 36, nullable = false, updatable = false)
    private String riderId;

    @Column(name = "declined_at", nullable = false, updatable = false)
    private Instant declinedAt = Instant.now();

    protected RiderJobDecline() {}

    public RiderJobDecline(String jobId, String riderId) {
        this.jobId = jobId;
        this.riderId = riderId;
    }
}
