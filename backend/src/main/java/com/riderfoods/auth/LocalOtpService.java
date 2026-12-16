package com.riderfoods.auth;

import com.riderfoods.api.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
@Profile("local")
public class LocalOtpService {
    private static final long CHALLENGE_LIFETIME_SECONDS = 300;
    private static final int MAX_ATTEMPTS = 5;

    private final AccountAuthService accountAuthService;
    private final String devCode;
    private final ConcurrentMap<String, Challenge> challenges = new ConcurrentHashMap<>();

    public LocalOtpService(
        AccountAuthService accountAuthService,
        @Value("${app.local-otp.code:246810}") String devCode
    ) {
        this.accountAuthService = accountAuthService;
        this.devCode = devCode;
    }

    public LocalOtpChallengeResponse requestCode(String rawPhone) {
        accountAuthService.requireLocalOtpRider(rawPhone);
        challenges.put(normalizePhone(rawPhone), new Challenge(Instant.now().plusSeconds(CHALLENGE_LIFETIME_SECONDS)));
        return new LocalOtpChallengeResponse(devCode, (int) CHALLENGE_LIFETIME_SECONDS, true);
    }

    public void verify(String rawPhone, String submittedCode) {
        String phone = normalizePhone(rawPhone);
        Challenge challenge = challenges.get(phone);
        if (challenge == null || Instant.now().isAfter(challenge.expiresAt)) {
            challenges.remove(phone);
            throw new ApiException(400, "Request a new local preview code.");
        }

        boolean matches = MessageDigest.isEqual(
            devCode.getBytes(StandardCharsets.UTF_8),
            submittedCode.getBytes(StandardCharsets.UTF_8)
        );
        if (!matches) {
            if (challenge.attempts.incrementAndGet() >= MAX_ATTEMPTS) challenges.remove(phone);
            throw new ApiException(400, "The local preview code is not correct.");
        }

        challenges.remove(phone, challenge);
    }

    private static String normalizePhone(String rawPhone) {
        String digits = rawPhone.replaceAll("\\D", "");
        return digits.length() == 12 && digits.startsWith("91") ? digits.substring(2) : digits;
    }

    private static final class Challenge {
        private final Instant expiresAt;
        private final java.util.concurrent.atomic.AtomicInteger attempts = new java.util.concurrent.atomic.AtomicInteger();

        private Challenge(Instant expiresAt) {
            this.expiresAt = expiresAt;
        }
    }
}
