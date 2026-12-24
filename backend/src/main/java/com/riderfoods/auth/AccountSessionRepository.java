package com.riderfoods.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface AccountSessionRepository extends JpaRepository<AccountSession, String> {
    Optional<AccountSession> findByTokenHashAndExpiresAtAfter(String tokenHash, Instant now);

    void deleteByTokenHash(String tokenHash);

    void deleteByAccount_Id(String accountId);
}
