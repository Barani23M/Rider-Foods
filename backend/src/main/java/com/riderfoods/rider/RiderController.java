package com.riderfoods.rider;

import com.riderfoods.api.HttpSupport;
import com.riderfoods.auth.AuthService;
import com.riderfoods.auth.RiderAccount;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.Map;

public final class RiderController {
    private final AuthService authService;
    private final RiderState riderState;

    public RiderController(AuthService authService, RiderState riderState) {
        this.authService = authService;
        this.riderState = riderState;
    }

    public boolean handle(HttpExchange exchange, String method, String path) throws IOException {
        if ("GET".equals(method) && "/api/rider/profile".equals(path)) {
            RiderAccount account = authService.requireVerifiedAccount(exchange);
            HttpSupport.send(exchange, 200, riderState.profileJson(account.getName()));
            return true;
        }
        if ("POST".equals(method) && "/api/rider/availability".equals(path)) {
            RiderAccount account = authService.requireVerifiedAccount(exchange);
            Map<String, String> form = HttpSupport.readForm(exchange);
            String online = form.get("online");
            if (!"true".equals(online) && !"false".equals(online)) {
                throw new com.riderfoods.api.ApiException(400, "Availability must be true or false.");
            }
            riderState.setAvailability(Boolean.parseBoolean(online));
            HttpSupport.send(exchange, 200, riderState.profileJson(account.getName()));
            return true;
        }
        return false;
    }
}
