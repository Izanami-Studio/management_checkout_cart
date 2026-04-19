package com.izanami.management_checkout_cart.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

@Configuration
public class AppConfig {

    // No timeout, no retry, no connection pool config - legacy style
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
