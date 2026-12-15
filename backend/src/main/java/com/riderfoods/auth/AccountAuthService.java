package com.riderfoods.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

@Service
public class AccountAuthService {
    private static final String COOKIE_NAME = "rider_foods_session";
    private static final Duration SESSION_LIFETIME = Duration.ofHours(12);

    private final UserAccountRepository accounts;
    private final AccountSessionRepository sessions;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String dummyPasswordHash;

    public AccountAuthService(
        UserAccountRepository accounts,
        AccountSessionRepository sessions,
        PasswordEncoder passwordEncoder
    ) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.passwordEncoder = passwordEncoder;
        this.dummyPasswordHash = passwordEncoder.encode("rider-foods-non-account-password");
    }

    @Transactional
    public AccountAuthResponse login(LoginRequest request, HttpServletRequest servletRequest, HttpServletResponse response) {
        String phone = normalizePhone(request.phone());
        UserAccount account = accounts.findByPhoneAndRole(phone, request.role()).orElse(null);
        String passwordHash = account == null || account.getPasswordHash() == null
            ? dummyPasswordHash
            : account.getPasswordHash();
        boolean passwordMatches = passwordEncoder.matches(request.password(), passwordHash);
        if (account == null || account.getPasswordHash() == null || !passwordMatches) {
            throw new InvalidCredentialsException();
        }
        return createSession(account, servletRequest, response);
    }

    @Transactional
    public AccountAuthResponse register(RegistrationRequest request, HttpServletRequest servletRequest, HttpServletResponse response) {
        UserAccount account = accounts.findByPhoneAndRole(normalizePhone(request.phone()), request.role())
            .orElseThrow(() -> new IllegalStateException("The registered account could not be loaded."));
        return createSession(account, servletRequest, response);
    }

    @Transactional(readOnly = true)
    public AuthSessionResponse currentSession(String token) {
        if (token == null || token.isBlank()) return AuthSessionResponse.signedOut();
        return sessions.findByTokenHashAndExpiresAtAfter(hashToken(token), Instant.now())
            .map(session -> AuthSessionResponse.signedIn(session.getAccount()))
            .orElseGet(AuthSessionResponse::signedOut);
    }

    @Transactional
    public void logout(String token, HttpServletRequest request, HttpServletResponse response) {
        if (token != null && !token.isBlank()) {
            sessions.deleteByTokenHash(hashToken(token));
        }
        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie("", request, Duration.ZERO).toString());
    }

    private AccountAuthResponse createSession(
        UserAccount account,
        HttpServletRequest request,
        HttpServletResponse response
    ) {
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        Instant expiresAt = Instant.now().plus(SESSION_LIFETIME);
        sessions.save(new AccountSession(account, hashToken(token), expiresAt));
        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie(token, request, SESSION_LIFETIME).toString());
        return AccountAuthResponse.from(account);
    }

    private static ResponseCookie sessionCookie(String value, HttpServletRequest request, Duration maxAge) {
        return ResponseCookie.from(COOKIE_NAME, value)
            .httpOnly(true)
            .secure(request.isSecure())
            .sameSite("Lax")
            .path("/")
            .maxAge(maxAge)
            .build();
    }

    private static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required for account session storage.", exception);
        }
    }

    private static String normalizePhone(String rawPhone) {
        String phone = rawPhone.replaceAll("\\D", "");
        if (phone.length() == 12 && phone.startsWith("91")) {
            return phone.substring(2);
        }
        return phone;
    }
}
