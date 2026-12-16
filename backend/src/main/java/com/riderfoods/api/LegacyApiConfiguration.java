package com.riderfoods.api;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.riderfoods.rider.RiderState;

@Configuration
public class LegacyApiConfiguration {
    @Bean
    RiderState riderState() {
        return new RiderState();
    }

    @Bean
    ApiRouter apiRouter(RiderState riderState) {
        return new ApiRouter(riderState);
    }
}
