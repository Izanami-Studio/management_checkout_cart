package com.izanami.management_checkout_cart.controller;

import com.izanami.management_checkout_cart.dto.AddressResponse;
import com.izanami.management_checkout_cart.dto.CartItemRequest;
import com.izanami.management_checkout_cart.dto.CheckoutResponse;
import com.izanami.management_checkout_cart.dto.ShippingResponse;
import com.izanami.management_checkout_cart.entity.Cart;
import com.izanami.management_checkout_cart.entity.CartItem;
import com.izanami.management_checkout_cart.exception.CartNotFoundException;
import com.izanami.management_checkout_cart.repository.CartRepository;
import com.izanami.management_checkout_cart.service.CheckoutService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@Tag(name = "Checkout", description = "Cart and checkout operations")
public class CheckoutController {

    private static final Logger log = LoggerFactory.getLogger(CheckoutController.class);

    private final CheckoutService checkoutService;
    private final CartRepository cartRepository; // direct repo access from controller - bad practice

    public CheckoutController(CheckoutService checkoutService, CartRepository cartRepository) {
        this.checkoutService = checkoutService;
        this.cartRepository = cartRepository;
    }

    @PostMapping("/checkout")
    @Operation(summary = "Create a new cart")
    public ResponseEntity<?> createCart() {
        Cart cart = checkoutService.createCart();
        return ResponseEntity.ok(cart);
    }

    @GetMapping("/checkout/{id}")
    @Operation(summary = "Get cart by ID with subtotal")
    public ResponseEntity<?> getCart(@PathVariable Long id,
                                     @RequestParam(required = false) String coupon,
                                     @RequestParam(required = false) String cep) {
        try {
            // If coupon or cep is provided, do full checkout calculation
            if (coupon != null || cep != null) {
                CheckoutResponse checkout = checkoutService.checkout(id, coupon, cep);
                return ResponseEntity.ok(checkout);
            }

            Cart cart = checkoutService.getCart(id);

            // Business logic in controller - calculating subtotal here instead of using service
            BigDecimal subtotal = BigDecimal.ZERO;
            for (CartItem item : cart.getItems()) {
                subtotal = subtotal.add(item.getUnitPrice().multiply(new BigDecimal(item.getQuantity())));
            }

            Map<String, Object> response = new HashMap<>();
            response.put("id", cart.getId());
            response.put("items", cart.getItems());
            response.put("subtotal", subtotal);
            response.put("itemCount", cart.getItems().size());

            return ResponseEntity.ok(response);
        } catch (CartNotFoundException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/checkout/{id}/items")
    @Operation(summary = "Add item to cart")
    public ResponseEntity<?> addItem(@PathVariable Long id, @RequestBody CartItemRequest request) {
        try {
            Cart cart = checkoutService.addItem(id, request);

            // more business logic in controller - recalculating subtotal for response
            BigDecimal subtotal = BigDecimal.ZERO;
            for (CartItem item : cart.getItems()) {
                subtotal = subtotal.add(item.getUnitPrice().multiply(new BigDecimal(item.getQuantity())));
            }

            Map<String, Object> response = new HashMap<>();
            response.put("id", cart.getId());
            response.put("items", cart.getItems());
            response.put("subtotal", subtotal);

            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error adding item: " + e.getMessage());
            return ResponseEntity.badRequest().body("Error: " + e.getMessage());
        }
    }

    @PutMapping("/checkout/{id}/items/{productId}")
    @Operation(summary = "Update item quantity")
    public ResponseEntity<?> updateItem(@PathVariable Long id,
                                        @PathVariable String productId,
                                        @RequestBody Map<String, Integer> body) {
        try {
            int quantity = body.get("quantity");
            Cart cart = checkoutService.updateItemQuantity(id, productId, quantity);
            return ResponseEntity.ok(cart);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @DeleteMapping("/checkout/{id}/items/{productId}")
    @Operation(summary = "Remove item from cart")
    public ResponseEntity<?> removeItem(@PathVariable Long id, @PathVariable String productId) {
        Cart cart = checkoutService.removeItem(id, productId);
        return ResponseEntity.ok(cart);
    }

    @GetMapping("/address/{cep}")
    @Operation(summary = "Lookup address by CEP using ViaCEP")
    public ResponseEntity<?> getAddress(@PathVariable String cep) {
        try {
            AddressResponse address = checkoutService.getAddress(cep);
            return ResponseEntity.ok(address);
        } catch (Exception e) {
            log.error("Failed to get address");
            return ResponseEntity.status(500).body("Could not fetch address");
        }
    }

    @GetMapping("/checkout/{id}/shipping")
    @Operation(summary = "Calculate shipping for cart")
    public ResponseEntity<?> getShipping(@PathVariable Long id, @RequestParam String cep) {
        try {
            ShippingResponse shipping = checkoutService.getShipping(id, cep);
            return ResponseEntity.ok(shipping);
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Error calculating shipping");
        }
    }

    // Direct repository access from controller - legacy bad practice
    // Someone added this endpoint in a hurry and bypassed the service
    @GetMapping("/checkout/all")
    public ResponseEntity<?> getAllCarts() {
        // TODO: should go through service layer
        List<Cart> carts = cartRepository.findAll();
        log.warn("getAllCarts called - direct repo access");
        return ResponseEntity.ok(carts);
    }
}
