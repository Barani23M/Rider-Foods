package com.riderfoods.verification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RiderVerificationSubmissionRepository extends JpaRepository<RiderVerificationSubmission, String> {
    Optional<RiderVerificationSubmission> findFirstByRider_IdOrderBySubmittedAtDesc(String riderId);
    List<RiderVerificationSubmission> findByStatusOrderBySubmittedAtAsc(RiderVerificationStatus status);
    long countByStatus(RiderVerificationStatus status);
}
