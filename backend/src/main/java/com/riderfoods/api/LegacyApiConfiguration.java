package com.riderfoods.api;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import com.riderfoods.marketplace.MarketplaceOrderRepository;
import com.riderfoods.marketplace.MarketplaceOrderWorkflowService;
import com.riderfoods.marketplace.RestaurantAvailabilityRepository;
import com.riderfoods.rider.RiderDispatchService;
import com.riderfoods.rider.RiderState;

@Configuration
public class LegacyApiConfiguration {
    @Bean
    RiderState riderState() {
        return new RiderState();
    }

    @Bean
    ApiRouter apiRouter(
        RiderState riderState,
        RiderDispatchService riderDispatchService,
        MarketplaceOrderRepository marketplaceOrderRepository,
        RestaurantAvailabilityRepository restaurantAvailabilityRepository,
        MarketplaceOrderWorkflowService marketplaceOrderWorkflowService,
        @Value("${app.customer-preview.enabled:false}") boolean customerPreviewEnabled,
        @Value("${app.admin-preview.enabled:false}") boolean adminPreviewEnabled
    ) {
        return new ApiRouter(
            riderState, riderDispatchService, marketplaceOrderRepository,
            restaurantAvailabilityRepository, marketplaceOrderWorkflowService,
            customerPreviewEnabled, adminPreviewEnabled
        );
    }
}
