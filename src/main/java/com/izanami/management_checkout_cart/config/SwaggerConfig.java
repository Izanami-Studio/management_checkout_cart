package com.izanami.management_checkout_cart.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Checkout Cart API")
                        .version("1.0.0")
                        .description("Legacy checkout and cart management service. This API manages shopping carts, calculates shipping, and processes checkouts."));
    }
}
