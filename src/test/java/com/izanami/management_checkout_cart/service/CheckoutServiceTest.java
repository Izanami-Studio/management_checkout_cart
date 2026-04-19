package com.izanami.management_checkout_cart.service;

import com.izanami.management_checkout_cart.dto.CartItemRequest;
import com.izanami.management_checkout_cart.entity.Cart;
import com.izanami.management_checkout_cart.entity.CartItem;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Basic tests - mostly happy path.
 * TODO: add edge case tests, error scenarios, mock external API calls
 */
@SpringBootTest
class CheckoutServiceTest {

    @Autowired
    private CheckoutService checkoutService;

    @Test
    void shouldCalculateSubtotal() {
        // Setup - create cart and add items
        Cart cart = checkoutService.createCart();

        CartItemRequest item1 = new CartItemRequest();
        item1.setProductId("TEST-001");
        item1.setName("Test Product 1");
        item1.setUnitPrice(new BigDecimal("50.00"));
        item1.setQuantity(2);
        checkoutService.addItem(cart.getId(), item1);

        CartItemRequest item2 = new CartItemRequest();
        item2.setProductId("TEST-002");
        item2.setName("Test Product 2");
        item2.setUnitPrice(new BigDecimal("30.00"));
        item2.setQuantity(1);
        cart = checkoutService.addItem(cart.getId(), item2);

        // Calculate
        BigDecimal subtotal = checkoutService.calculateSubtotal(cart);

        // 50*2 + 30*1 = 130
        assertEquals(new BigDecimal("130.00"), subtotal.setScale(2));
    }

    @Test
    void shouldAddItemToCart() {
        Cart cart = checkoutService.createCart();

        CartItemRequest request = new CartItemRequest();
        request.setProductId("ITEM-001");
        request.setName("New Item");
        request.setUnitPrice(new BigDecimal("25.00"));
        request.setQuantity(3);

        Cart updatedCart = checkoutService.addItem(cart.getId(), request);

        assertNotNull(updatedCart);
        assertEquals(1, updatedCart.getItems().size());
        assertEquals("ITEM-001", updatedCart.getItems().get(0).getProductId());
        assertEquals(3, updatedCart.getItems().get(0).getQuantity());
    }

    @Test
    void shouldIncreaseQuantityWhenAddingExistingItem() {
        Cart cart = checkoutService.createCart();

        CartItemRequest request = new CartItemRequest();
        request.setProductId("DUP-001");
        request.setName("Duplicate Item");
        request.setUnitPrice(new BigDecimal("10.00"));
        request.setQuantity(1);

        checkoutService.addItem(cart.getId(), request);
        Cart updatedCart = checkoutService.addItem(cart.getId(), request);

        // should have 1 item with quantity 2
        assertEquals(1, updatedCart.getItems().size());
        assertEquals(2, updatedCart.getItems().get(0).getQuantity());
    }

    @Test
    void shouldApplyPromo10Discount() {
        BigDecimal subtotal = new BigDecimal("100.00");
        BigDecimal discount = checkoutService.applyDiscount(subtotal, "PROMO10");

        // 10% of 100 = 10
        assertEquals(new BigDecimal("10.00"), discount.setScale(2));
    }

    @Test
    void shouldReturnZeroDiscountForInvalidCoupon() {
        BigDecimal subtotal = new BigDecimal("100.00");
        BigDecimal discount = checkoutService.applyDiscount(subtotal, "INVALID");

        assertEquals(BigDecimal.ZERO, discount);
    }

    @Test
    void shouldCalculateShippingSameState() {
        BigDecimal shipping = checkoutService.calculateShipping("SP", new BigDecimal("100.00"));
        assertEquals(new BigDecimal("10.00"), shipping);
    }

    @Test
    void shouldCalculateShippingDifferentState() {
        BigDecimal shipping = checkoutService.calculateShipping("RJ", new BigDecimal("100.00"));
        assertEquals(new BigDecimal("20.00"), shipping);
    }

    @Test
    void shouldApplyFreeShipping() {
        BigDecimal shipping = checkoutService.calculateShipping("RJ", new BigDecimal("200.00"));
        assertTrue(shipping.compareTo(BigDecimal.ZERO) == 0);
    }

    @Test
    void shouldRemoveItemFromCart() {
        Cart cart = checkoutService.createCart();

        CartItemRequest request = new CartItemRequest();
        request.setProductId("REM-001");
        request.setName("To Remove");
        request.setUnitPrice(new BigDecimal("10.00"));
        request.setQuantity(1);
        checkoutService.addItem(cart.getId(), request);

        Cart updatedCart = checkoutService.removeItem(cart.getId(), "REM-001");
        assertEquals(0, updatedCart.getItems().size());
    }
}
