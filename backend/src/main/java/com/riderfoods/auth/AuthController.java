package com.riderfoods.auth;

import com.riderfoods.api.HttpSupport;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.Map;

public final class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    public boolean handle(HttpExchange exchange, String method, String path) throws IOException {
        if ("GET".equals(method) && "/api/auth/session".equals(path)) {
            HttpSupport.send(exchange, 200, sessionJson(authService.currentAccount(exchange)));
            return true;
        }
        if ("POST".equals(method) && "/api/auth/request-code".equals(path)) {
            Map<String, String> form = HttpSupport.readForm(exchange);
            String code = authService.requestCode(form.get("phone"), form.get("intent"), form.get("name"));
            HttpSupport.send(exchange, 200, "{\"demoCode\":\"" + code + "\",\"expiresInSeconds\":300,\"demo\":true}");
            return true;
        }
        if ("POST".equals(method) && "/api/auth/verify-code".equals(path)) {
            Map<String, String> form = HttpSupport.readForm(exchange);
            RiderAccount account = authService.verifyCode(form.get("phone"), form.get("code"), form.get("intent"));
            authService.startSession(exchange, account);
            HttpSupport.send(exchange, 200, sessionJson(account));
            return true;
        }
        if ("POST".equals(method) && "/api/auth/complete-demo-kyc".equals(path)) {
            RiderAccount account = authService.completeDemoKyc(exchange);
            HttpSupport.send(exchange, 200, sessionJson(account));
            return true;
        }
        if ("POST".equals(method) && "/api/auth/logout".equals(path)) {
            authService.endSession(exchange);
            HttpSupport.send(exchange, 200, "{\"ok\":true}");
            return true;
        }
        return false;
    }

    private static String sessionJson(RiderAccount account) {
        return account == null
            ? "{\"authenticated\":false,\"kycComplete\":false}"
            : "{\"authenticated\":true,\"kycComplete\":" + account.isKycComplete() + "}";
    }
}
