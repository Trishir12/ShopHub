package com.ecommerce.cart_order_service.Controller;

import com.ecommerce.cart_order_service.Model.CartItems;
import com.ecommerce.cart_order_service.Service.CartItemsService;
import com.ecommerce.cart_order_service.util.AuthValidator;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/cart")
@CrossOrigin(origins = "*") 
public class CartItemsController {

    @Autowired
    private CartItemsService cartService;

    @Autowired
    private AuthValidator authValidator;

    
    @PostMapping("/add")
    public ResponseEntity<?> addToCart(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @Valid @RequestBody CartItems item) {


        System.out.println("🛒 Incoming Add-to-Cart request: " + item);

        Map<String, Object> claims = authValidator.validateToken(authHeader);
        String role = (String) claims.get("role");
        System.out.println("✅ Token validated for user role: " + role);

        if (!"END_USER".equalsIgnoreCase(role)) {
            return ResponseEntity.status(403).body(Map.of("error", "Only END_USER can add to cart."));
        }

        try {
            cartService.addToCart(item);
            System.out.println("✅ Added to cart in DB: " + item);
            return ResponseEntity.ok(Map.of("success", true, "message", "Item added to cart"));
        } catch (RuntimeException e) {
            System.err.println("❌ Add to cart failed: " + e.getMessage());
            return ResponseEntity.status(400).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            System.err.println("❌ Unexpected error adding to cart: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of("error", "Failed to add to cart: " + e.getMessage()));
        }
    }



    @GetMapping("/get/{userId}")
    public ResponseEntity<List<CartItems>> getCart(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable("userId") Long userId) {

        authValidator.validateToken(authHeader); // ensures valid token
        List<CartItems> cartItems = cartService.getCartByUser(userId);
        return ResponseEntity.ok(cartItems);
    }

   
    @PutMapping("/update")
    public ResponseEntity<?> updateCart(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @Valid @RequestBody CartItems item) {

        authValidator.validateToken(authHeader);
        cartService.updateCart(item);
        return ResponseEntity.ok(Map.of("success", true, "message", "Cart updated"));
    }

    
    @DeleteMapping("/remove")
    public ResponseEntity<?> removeFromCart(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @Valid @RequestBody CartItems item) {

        authValidator.validateToken(authHeader);
        cartService.removeFromCart(item.getUserId(), item.getProductId(), item.getMerchantId());
        return ResponseEntity.ok(Map.of("success", true, "message", "Item removed"));
    }

    
    @DeleteMapping("/clear/{userId}")
    public ResponseEntity<?> clearCart(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @PathVariable Long userId) {

        authValidator.validateToken(authHeader);
        cartService.clearCart(userId);
        return ResponseEntity.ok(Map.of("success", true, "message", "Cart cleared"));
    }
}
