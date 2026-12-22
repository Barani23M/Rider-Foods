package com.riderfoods.verification;

import com.riderfoods.api.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Service
public class ManualReviewAdminAuthService {
    private static final String COOKIE_NAME = "rider_foods_review_admin";
    private static final Duration SESSION_LIFETIME = Duration.ofHours(2);
    private static final long LOGIN_WINDOW_MILLIS = Duration.ofMinutes(15).toMillis();
    private static final int MAX_LOGIN_FAILURES = 5;

    private final ManualReviewAdminSessionRepository sessions;
    private final SecureRandom random = new SecureRandom();
    private final String username;
    private final String password;
    private final Map<String, LoginAttemptWindow> loginAttempts = new HashMap<>();

    public ManualReviewAdminAuthService(
        ManualReviewAdminSessionRepository sessions,
        @Value("${app.manual-review.username:}") String username,
        @Value("${app.manual-review.password:}") String password
    ) {
        this.sessions = sessions;
        this.username = username;
        this.password = password;
    }

    @Transactional
    public synchronized void login(
        String submittedUsername,
        String submittedPassword,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        if (username.isBlank() || password.isBlank()) {
            throw new ApiException(503, "Manual review admin access is not configured.");
        }
        if (password.length() < 16 || username.length() > 80) {
            throw new ApiException(503, "Configure an admin password of at least 16 characters and a username under 80 characters.");
        }
        if (loginAttempts.size() >= 1000) {
            loginAttempts.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= System.currentTimeMillis());
        }
        String remoteAddress = request.getRemoteAddr();
        long now = System.currentTimeMillis();
        LoginAttemptWindow window = loginAttempts.get(remoteAddress);
        if (window != null && window.expiresAt() <= now) {
            loginAttempts.remove(remoteAddress);
            window = null;
        }
        if (window != null && window.failures() >= MAX_LOGIN_FAILURES) {
            throw new ApiException(429, "Too many sign-in attempts. Try again in 15 minutes.");
        }
        if (window == null && loginAttempts.size() >= 1000) {
            throw new ApiException(429, "Too many admin sign-in requests. Try again later.");
        }
        if (!constantTimeEquals(username, submittedUsername) || !constantTimeEquals(password, submittedPassword)) {
            long expiresAt = window == null ? now + LOGIN_WINDOW_MILLIS : window.expiresAt();
            int failures = window == null ? 1 : window.failures() + 1;
            loginAttempts.put(remoteAddress, new LoginAttemptWindow(expiresAt, failures));
            throw new ApiException(401, "The admin username or password is incorrect.");
        }
        loginAttempts.remove(remoteAddress);
        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        sessions.deleteByExpiresAtBefore(Instant.now());
        sessions.save(new ManualReviewAdminSession(hashToken(token), Instant.now().plus(SESSION_LIFETIME)));
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(token, request, SESSION_LIFETIME).toString());
    }

    @Transactional(readOnly = true)
    public String requireAdmin(String token) {
        if (token == null || token.isBlank()) throw new ApiException(401, "Admin sign-in is required.");
        return sessions.findByTokenHashAndExpiresAtAfter(hashToken(token), Instant.now())
            .map(ignored -> username)
            .orElseThrow(() -> new ApiException(401, "Admin sign-in is required."));
    }

    @Transactional
    public void logout(String token, HttpServletRequest request, HttpServletResponse response) {
        if (token != null && !token.isBlank()) sessions.deleteByTokenHash(hashToken(token));
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", request, Duration.ZERO).toString());
    }

    private static ResponseCookie cookie(String value, HttpServletRequest request, Duration maxAge) {
        return ResponseCookie.from(COOKIE_NAME, value)
            .httpOnly(true)
            .secure(request.isSecure())
            .sameSite("Strict")
            .path("/api/admin")
            .maxAge(maxAge)
            .build();
    }

    private static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required for admin session storage.", exception);
        }
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (actual == null) return false;
        return MessageDigest.isEqual(
            expected.getBytes(StandardCharsets.UTF_8),
            actual.getBytes(StandardCharsets.UTF_8)
        );
    }

    private record LoginAttemptWindow(long expiresAt, int failures) {}
}
