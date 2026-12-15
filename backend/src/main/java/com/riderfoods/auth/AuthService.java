package com.riderfoods.auth;

import com.riderfoods.api.ApiException;
import com.sun.net.httpserver.HttpExchange;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

public final class AuthService {
    private static final long OTP_LIFETIME_NANOS = TimeUnit.MINUTES.toNanos(5);
    private static final long SESSION_LIFETIME_NANOS = TimeUnit.HOURS.toNanos(8);
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final String COOKIE_NAME = "rider_session";
    private final SecureRandom random = new SecureRandom();
    private final Map<String, RiderAccount> accountsByPhone = new HashMap<>();
    private final Map<String, OtpChallenge> challengesByPhone = new HashMap<>();
    private final Map<String, DemoSession> sessions = new HashMap<>();

    public synchronized String requestCode(String rawPhone, String intent, String rawName) {
        String phone = normalizePhone(rawPhone);
        if (!"register".equals(intent) && !"login".equals(intent)) {
            throw new ApiException(400, "Choose registration or login.");
        }
        RiderAccount existing = accountsByPhone.get(phone);
        String name = rawName == null ? "" : rawName.trim();
        if ("register".equals(intent)) {
            if (existing != null) throw new ApiException(409, "An account already exists for this demo number. Log in instead.");
            if (name.length() < 2 || name.length() > 80) {
                throw new ApiException(400, "Enter a name between 2 and 80 characters.");
            }
        } else if (existing == null) {
            throw new ApiException(404, "No demo account was found for this number. Register first.");
        }
        byte[] randomCode = new byte[4];
        random.nextBytes(randomCode);
        int numericCode = Math.floorMod(java.nio.ByteBuffer.wrap(randomCode).getInt(), 1_000_000);
        String code = String.format(java.util.Locale.ROOT, "%06d", numericCode);
        challengesByPhone.put(phone, new OtpChallenge(code, intent, name, System.nanoTime() + OTP_LIFETIME_NANOS));
        return code;
    }

    public synchronized RiderAccount verifyCode(String rawPhone, String code, String intent) {
        String phone = normalizePhone(rawPhone);
        OtpChallenge challenge = challengesByPhone.get(phone);
        if (challenge == null || !challenge.intent.equals(intent)) {
            throw new ApiException(400, "Request a new demo verification code.");
        }
        if (System.nanoTime() > challenge.expiresAtNanos) {
            challengesByPhone.remove(phone);
            throw new ApiException(400, "That demo code expired. Request a new one.");
        }
        if (code == null || !challenge.code.equals(code)) {
            challenge.attempts++;
            if (challenge.attempts >= MAX_OTP_ATTEMPTS) challengesByPhone.remove(phone);
            throw new ApiException(400, "That demo code is not correct.");
        }
        challengesByPhone.remove(phone);
        RiderAccount account = accountsByPhone.get(phone);
        if ("register".equals(intent)) {
            if (account != null) throw new ApiException(409, "An account already exists for this demo number. Log in instead.");
            account = new RiderAccount(challenge.name);
            accountsByPhone.put(phone, account);
        } else if (account == null) {
            throw new ApiException(404, "No demo account was found for this number. Register first.");
        }
        return account;
    }

    public synchronized void startSession(HttpExchange exchange, RiderAccount account) {
        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        long now = System.nanoTime();
        sessions.values().removeIf(session -> now > session.expiresAtNanos);
        sessions.put(token, new DemoSession(account, now + SESSION_LIFETIME_NANOS));
        exchange.getResponseHeaders().add("Set-Cookie",
            COOKIE_NAME + "=" + token + "; Path=/; HttpOnly; SameSite=Strict; Max-Age=28800");
    }

    public synchronized RiderAccount currentAccount(HttpExchange exchange) {
        String token = sessionToken(exchange);
        DemoSession session = token == null ? null : sessions.get(token);
        if (session == null) return null;
        if (System.nanoTime() > session.expiresAtNanos) {
            sessions.remove(token);
            return null;
        }
        return session.account;
    }

    public synchronized RiderAccount requireAccount(HttpExchange exchange) {
        RiderAccount account = currentAccount(exchange);
        if (account == null) throw new ApiException(401, "Please log in to continue.");
        return account;
    }

    public synchronized RiderAccount requireVerifiedAccount(HttpExchange exchange) {
        RiderAccount account = requireAccount(exchange);
        if (!account.isKycComplete()) throw new ApiException(403, "Complete the demo onboarding step to continue.");
        return account;
    }

    public synchronized RiderAccount completeDemoKyc(HttpExchange exchange) {
        RiderAccount account = requireAccount(exchange);
        account.completeKyc();
        return account;
    }

    public synchronized void endSession(HttpExchange exchange) {
        String token = sessionToken(exchange);
        if (token != null) sessions.remove(token);
        exchange.getResponseHeaders().add("Set-Cookie",
            COOKIE_NAME + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
    }

    private String sessionToken(HttpExchange exchange) {
        List<String> cookies = exchange.getRequestHeaders().get("Cookie");
        if (cookies == null) return null;
        for (String cookieHeader : cookies) {
            for (String cookie : cookieHeader.split(";")) {
                String[] parts = cookie.trim().split("=", 2);
                if (parts.length == 2 && COOKIE_NAME.equals(parts[0])) return parts[1];
            }
        }
        return null;
    }

    private static String normalizePhone(String rawPhone) {
        if (rawPhone == null) throw new ApiException(400, "Enter a demo mobile number.");
        String digits = rawPhone.replaceAll("\\D", "");
        if (digits.length() == 12 && digits.startsWith("91")) digits = digits.substring(2);
        if (!digits.matches("[6-9][0-9]{9}")) {
            throw new ApiException(400, "Enter a valid 10-digit Indian demo mobile number.");
        }
        return digits;
    }

    private static final class DemoSession {
        private final RiderAccount account;
        private final long expiresAtNanos;

        private DemoSession(RiderAccount account, long expiresAtNanos) {
            this.account = account;
            this.expiresAtNanos = expiresAtNanos;
        }
    }

    private static final class OtpChallenge {
        private final String code;
        private final String intent;
        private final String name;
        private final long expiresAtNanos;
        private int attempts;

        private OtpChallenge(String code, String intent, String name, long expiresAtNanos) {
            this.code = code;
            this.intent = intent;
            this.name = name;
            this.expiresAtNanos = expiresAtNanos;
        }
    }
}
