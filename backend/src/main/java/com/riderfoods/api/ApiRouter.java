package com.riderfoods.api;

import com.riderfoods.auth.AuthService;
import com.riderfoods.jobs.JobController;
import com.riderfoods.marketplace.MarketplaceController;
import com.riderfoods.marketplace.MarketplaceOrderRepository;
import com.riderfoods.marketplace.MarketplaceOrderWorkflowService;
import com.riderfoods.marketplace.RestaurantAvailabilityRepository;
import com.riderfoods.rider.RiderDispatchService;
import com.riderfoods.rider.RiderController;
import com.riderfoods.rider.RiderState;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;

public final class ApiRouter implements HttpHandler {
    private final RiderController riderController;
    private final JobController jobController;
    private final MarketplaceController marketplaceController;

    public ApiRouter() {
        this(new RiderState());
    }

    public ApiRouter(RiderState riderState) {
        this(riderState, null, null, null, null, false, false);
    }

    public ApiRouter(
        RiderState riderState,
        RiderDispatchService riderDispatchService,
        MarketplaceOrderRepository marketplaceOrderRepository,
        RestaurantAvailabilityRepository restaurantAvailabilityRepository,
        MarketplaceOrderWorkflowService marketplaceOrderWorkflowService,
        boolean customerPreviewEnabled,
        boolean adminPreviewEnabled
    ) {
        AuthService authService = new AuthService();
        riderController = new RiderController(authService, riderState);
        jobController = new JobController(authService, riderState);
        marketplaceController = new MarketplaceController(
            riderState, riderDispatchService, marketplaceOrderRepository,
            restaurantAvailabilityRepository, marketplaceOrderWorkflowService,
            customerPreviewEnabled, adminPreviewEnabled
        );
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            if ("GET".equals(method) && "/api/health".equals(path)) {
                HttpSupport.send(exchange, 200, "{\"status\":\"ok\",\"mode\":\"demo\"}");
            } else if (riderController.handle(exchange, method, path)) {
                return;
            } else if (jobController.handle(exchange, method, path)) {
                return;
            } else if (marketplaceController.handle(exchange, method, path)) {
                return;
            } else {
                HttpSupport.send(exchange, 404, HttpSupport.jsonError("API route not found."));
            }
        } catch (ApiException exception) {
            HttpSupport.send(exchange, exception.getStatus(), HttpSupport.jsonError(exception.getMessage()));
        } catch (IOException exception) {
            HttpSupport.send(exchange, 500, HttpSupport.jsonError("The request could not be saved. Please try again."));
        } finally {
            exchange.close();
        }
    }
}
