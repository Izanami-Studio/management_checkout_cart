package com.izanami.management_checkout_cart.client;

import com.izanami.management_checkout_cart.dto.AddressResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * Client for ViaCEP API.
 * NOTE: This client exists but the CheckoutService sometimes calls the API directly
 * instead of using this class. This is a known legacy inconsistency.
 */
@Component
public class ViaCepClient {

    private static final Logger log = LoggerFactory.getLogger(ViaCepClient.class);

    private final RestTemplate restTemplate;

    private static final String VIACEP_URL = "https://viacep.com.br/ws/{cep}/json/";

    public ViaCepClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public AddressResponse getAddress(String cep) {
        log.info("ViaCepClient - fetching address for CEP: " + cep);
        // no timeout, no retry, no circuit breaker
        String url = "https://viacep.com.br/ws/" + cep + "/json/";
        return restTemplate.getForObject(url, AddressResponse.class);
    }
}
