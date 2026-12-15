package com.riderfoods.jobs;

import com.riderfoods.api.ApiException;
import com.riderfoods.api.HttpSupport;
import com.riderfoods.auth.AuthService;
import com.riderfoods.rider.RiderState;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.util.Map;

public final class JobController {
    private final AuthService authService;
    private final RiderState riderState;

    public JobController(AuthService authService, RiderState riderState) {
        this.authService = authService;
        this.riderState = riderState;
    }

    public boolean handle(HttpExchange exchange, String method, String path) throws IOException {
        if ("GET".equals(method) && "/api/rider/jobs".equals(path)) {
            authService.requireVerifiedAccount(exchange);
            String filter = HttpSupport.queryValue(exchange.getRequestURI().getRawQuery(), "filter");
            HttpSupport.send(exchange, 200, riderState.jobsJson(filter == null ? "available" : filter));
            return true;
        }
        if ("POST".equals(method) && path.matches("/api/rider/jobs/[A-Z0-9-]+/(accept|decline|status)")) {
            authService.requireVerifiedAccount(exchange);
            handleAction(exchange, path);
            return true;
        }
        return false;
    }

    private void handleAction(HttpExchange exchange, String path) throws IOException {
        String[] parts = path.split("/");
        String jobId = parts[4];
        String action = parts[5];
        PartnerJob job;
        switch (action) {
            case "accept" -> job = riderState.accept(jobId);
            case "decline" -> job = riderState.decline(jobId);
            case "status" -> {
                Map<String, String> form = HttpSupport.readForm(exchange);
                String status = form.get("status");
                if (!"PICKED_UP".equals(status) && !"DELIVERED".equals(status)) {
                    throw new ApiException(400, "Choose a valid delivery status.");
                }
                job = riderState.updateStatus(jobId, status);
            }
            default -> throw new ApiException(404, "Job action not found.");
        }
        HttpSupport.send(exchange, 200, job.toJson());
    }
}
