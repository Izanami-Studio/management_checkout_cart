package com.izanami.management_checkout_cart.service;

import com.izanami.management_checkout_cart.client.ViaCepClient;
import com.izanami.management_checkout_cart.dto.AddressResponse;
import com.izanami.management_checkout_cart.dto.CartItemRequest;
import com.izanami.management_checkout_cart.dto.CheckoutResponse;
import com.izanami.management_checkout_cart.dto.ShippingResponse;
import com.izanami.management_checkout_cart.entity.Cart;
import com.izanami.management_checkout_cart.entity.CartItem;
import com.izanami.management_checkout_cart.exception.CartNotFoundException;
import com.izanami.management_checkout_cart.exception.GenericException;
import com.izanami.management_checkout_cart.repository.CartItemRepository;
import com.izanami.management_checkout_cart.repository.CartRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * CheckoutService - handles everything related to cart management, pricing,
 * discount, shipping, address lookup, and checkout.
 *
 * Known issues:
 * - This is a God class with too many responsibilities
 * - Subtotal calculation is duplicated in multiple methods
 * - Shipping logic is duplicated (here and inline in checkout method)
 * - ViaCepClient is injected but not always used (sometimes calls API directly)
 * - Discount logic is hardcoded
 * - No proper validation
 */
@Service
public class CheckoutService {

    private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final RestTemplate restTemplate;
    private final ViaCepClient viaCepClient; // injected but not always used

    // Hardcoded store state - should be in config
    private static final String STORE_STATE = "SP";

    public CheckoutService(CartRepository cartRepository,
                           CartItemRepository cartItemRepository,
                           RestTemplate restTemplate,
                           ViaCepClient viaCepClient) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.restTemplate = restTemplate;
        this.viaCepClient = viaCepClient;
    }

    // ==================== Cart Management ====================

    public Cart createCart() {
        log.info("Creating new cart");
        Cart cart = new Cart();
        return cartRepository.save(cart);
    }

    public Cart getCart(Long id) {
        return cartRepository.findById(id)
                .orElseThrow(() -> new CartNotFoundException("Cart not found: " + id));
    }

    /**
     * Add item to cart. If the item already exists (same productId), increase quantity.
     */
    public Cart addItem(Long cartId, CartItemRequest request) {
        log.info("Adding item to cart");
        Cart cart = getCart(cartId);

        // check if item already exists
        for (CartItem item : cart.getItems()) {
            if (item.getProductId().equals(request.getProductId())) {
                item.setQuantity(item.getQuantity() + request.getQuantity());
                log.info("Item already exists, increasing quantity");
                return cartRepository.save(cart);
            }
        }

        // create new item
        CartItem newItem = new CartItem();
        newItem.setProductId(request.getProductId());
        newItem.setName(request.getName());
        newItem.setUnitPrice(request.getUnitPrice());
        newItem.setQuantity(request.getQuantity());
        newItem.setCart(cart);
        cart.getItems().add(newItem);

        return cartRepository.save(cart);
    }

    public Cart updateItemQuantity(Long cartId, String productId, int quantity) {
        Cart cart = getCart(cartId);

        for (CartItem item : cart.getItems()) {
            if (item.getProductId().equals(productId)) {
                if (quantity <= 0) {
                    cart.getItems().remove(item);
                    log.warn("Quantity <= 0, removing item");
                } else {
                    item.setQuantity(quantity);
                }
                return cartRepository.save(cart);
            }
        }

        // no proper error handling - just throws generic
        throw new GenericException("Item not found in cart: " + productId);
    }

    public Cart removeItem(Long cartId, String productId) {
        log.info("Removing item from cart");
        Cart cart = getCart(cartId);
        cart.getItems().removeIf(item -> item.getProductId().equals(productId));
        return cartRepository.save(cart);
    }

    // ==================== Subtotal ====================

    // Subtotal calculation - NOTE: this is also duplicated in getShipping() and checkout()
    public BigDecimal calculateSubtotal(Cart cart) {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartItem item : cart.getItems()) {
            subtotal = subtotal.add(item.getUnitPrice().multiply(new BigDecimal(item.getQuantity())));
        }
        log.info("Subtotal calculated: " + subtotal);
        return subtotal;
    }

    // ==================== Discount ====================

    // Hardcoded discount logic - should be in its own service or strategy
    public BigDecimal applyDiscount(BigDecimal subtotal, String coupon) {
        // PROMO10 gives 10% discount
        if (coupon != null && coupon.equals("PROMO10")) {
            BigDecimal discount = subtotal.multiply(new BigDecimal("0.10"));
            log.info("Applied PROMO10 discount: " + discount);
            return discount;
        }
        // PROMO20 gives 20% - added later by another dev, no tests
        if (coupon != null && coupon.equals("PROMO20")) {
            BigDecimal discount = subtotal.multiply(new BigDecimal("0.20"));
            return discount;
        }
        return BigDecimal.ZERO;
    }

    // ==================== Address Lookup ====================

    // Calls ViaCEP directly using RestTemplate instead of using ViaCepClient
    public AddressResponse getAddress(String cep) {
        log.info("Calling ViaCEP for: " + cep);
        try {
            // NOTE: should use viaCepClient but calls directly - legacy inconsistency
            String url = "https://viacep.com.br/ws/" + cep + "/json/";
            AddressResponse response = restTemplate.getForObject(url, AddressResponse.class);
            return response;
        } catch (Exception e) {
            log.error("Error calling ViaCEP");
            throw new GenericException("Failed to fetch address for CEP: " + cep);
        }
    }

    // ==================== Shipping ====================

    public BigDecimal calculateShipping(String destinationState, BigDecimal subtotal) {
        // free shipping for orders >= R$200
        if (subtotal.compareTo(new BigDecimal("200")) >= 0) {
            log.info("Free shipping applied");
            return BigDecimal.ZERO;
        }

        if (STORE_STATE.equals(destinationState)) {
            return new BigDecimal("10.00");
        } else {
            return new BigDecimal("20.00");
        }
    }

    public ShippingResponse getShipping(Long cartId, String cep) {
        Cart cart = getCart(cartId);

        // subtotal calculation DUPLICATED here instead of calling calculateSubtotal()
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartItem item : cart.getItems()) {
            subtotal = subtotal.add(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }

        AddressResponse address = getAddress(cep);
        BigDecimal shippingCost = calculateShipping(address.getUf(), subtotal);

        ShippingResponse response = new ShippingResponse();
        response.setShippingCost(shippingCost);
        response.setDestinationState(address.getUf());
        response.setOriginState(STORE_STATE);
        response.setFreeShipping(shippingCost.compareTo(BigDecimal.ZERO) == 0);

        return response;
    }

    // ==================== Checkout ====================

    /**
     * Full checkout process. Calculates subtotal, applies discount, resolves address,
     * calculates shipping, and returns the final checkout response.
     *
     * Known problems:
     * - subtotal is calculated inline (duplicated from calculateSubtotal)
     * - shipping logic is duplicated inline instead of calling calculateShipping()
     * - too many responsibilities in one method
     */
    public CheckoutResponse checkout(Long cartId, String coupon, String cep) {
        log.info("Starting checkout for cart: " + cartId);

        Cart cart = getCart(cartId);

        if (cart.getItems().isEmpty()) {
            log.warn("Cart is empty");
            throw new GenericException("Cannot checkout with empty cart");
        }

        // DUPLICATED subtotal calculation (copy-pasted instead of calling calculateSubtotal)
        BigDecimal subtotal = BigDecimal.ZERO;
        for (CartItem item : cart.getItems()) {
            BigDecimal itemTotal = item.getUnitPrice().multiply(new BigDecimal(item.getQuantity()));
            subtotal = subtotal.add(itemTotal);
        }

        BigDecimal discount = applyDiscount(subtotal, coupon);

        // Shipping - logic partially duplicated inline
        BigDecimal shipping = BigDecimal.ZERO;
        if (cep != null && !cep.isEmpty()) {
            try {
                AddressResponse address = getAddress(cep);
                // duplicated shipping logic - should call calculateShipping()
                if (subtotal.subtract(discount).compareTo(new BigDecimal("200")) >= 0) {
                    shipping = BigDecimal.ZERO;
                } else if (STORE_STATE.equals(address.getUf())) {
                    shipping = new BigDecimal("10.00");
                } else {
                    shipping = new BigDecimal("20.00");
                }
            } catch (Exception e) {
                log.warn("Could not calculate shipping, defaulting to 0");
                shipping = BigDecimal.ZERO;
            }
        }

        BigDecimal total = subtotal.subtract(discount).add(shipping);

        // Build response
        CheckoutResponse response = new CheckoutResponse();
        response.setCartId(cart.getId());
        response.setSubtotal(subtotal);
        response.setDiscount(discount);
        response.setShipping(shipping);
        response.setTotal(total);
        response.setCoupon(coupon);

        // Build item list
        List<CheckoutResponse.CartItemResponse> itemResponses = new ArrayList<>();
        for (CartItem item : cart.getItems()) {
            CheckoutResponse.CartItemResponse itemResp = new CheckoutResponse.CartItemResponse();
            itemResp.setProductId(item.getProductId());
            itemResp.setName(item.getName());
            itemResp.setUnitPrice(item.getUnitPrice());
            itemResp.setQuantity(item.getQuantity());
            // another inline calculation
            itemResp.setItemTotal(item.getUnitPrice().multiply(new BigDecimal(item.getQuantity())));
            itemResponses.add(itemResp);
        }
        response.setItems(itemResponses);

        log.info("Checkout completed. Total: " + total);
        return response;
    }
}
