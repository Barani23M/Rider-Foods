package com.riderfoods.verification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface ManualReviewAdminSessionRepository extends JpaRepository<ManualReviewAdminSession, String> {
    Optional<ManualReviewAdminSession> findByTokenHashAndExpiresAtAfter(String tokenHash, Instant now);
    void deleteByTokenHash(String tokenHash);
    void deleteByExpiresAtBefore(Instant now);
}
