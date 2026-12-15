package com.riderfoods.api;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LegacyApiConfiguration {
    @Bean
    ApiRouter apiRouter() {
        return new ApiRouter();
    }
}
