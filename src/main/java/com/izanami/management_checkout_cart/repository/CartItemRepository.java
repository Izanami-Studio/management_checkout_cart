package com.izanami.management_checkout_cart.repository;

import com.izanami.management_checkout_cart.entity.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    Optional<CartItem> findByCartIdAndProductId(Long cartId, String productId);

    void deleteByCartIdAndProductId(Long cartId, String productId);
}
