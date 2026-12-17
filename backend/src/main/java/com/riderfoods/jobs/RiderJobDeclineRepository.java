package com.riderfoods.jobs;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RiderJobDeclineRepository extends JpaRepository<RiderJobDecline, String> {
    boolean existsByJobIdAndRiderId(String jobId, String riderId);
}
