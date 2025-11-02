package com.ecommerce.cart_order_service.Service;

import com.ecommerce.cart_order_service.Model.CartItems;
import com.ecommerce.cart_order_service.Repository.CartItemsRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Optional;

@Service
public class CartItemsService {

    @Autowired
    private CartItemsRepository repo;

    @Autowired
    private RestTemplate restTemplate;

    @Value("${product.service.url}")
    private String productServiceUrl;


    public CartItems addToCart(CartItems item) {

        // Fetch product to validate and check stock
        Object productData;
        try {
            productData = restTemplate.getForObject(productServiceUrl + "/products/" + item.getProductId(), Object.class);
        } catch (Exception e) {
            throw new RuntimeException("Invalid Product ID: " + item.getProductId());
        }


        if (item.getMerchantId() == null) {
            System.out.println("⚠️ Merchant ID missing — assigning default 1");
            item.setMerchantId(1L);
        }

        // Check available stock from product service
        int availableStock = getAvailableStock(productData, item.getMerchantId());
        System.out.println("📦 Available stock for product " + item.getProductId() + ", merchant " + item.getMerchantId() + ": " + availableStock);

        // Get current quantity in cart
        Optional<CartItems> existing = repo.findByUserIdAndProductIdAndMerchantId(
                item.getUserId(), item.getProductId(), item.getMerchantId());

        int currentCartQuantity = existing.map(CartItems::getQuantity).orElse(0);
        int newTotalQuantity = currentCartQuantity + item.getQuantity();

        // Validate: Can't add more than available stock
        if (newTotalQuantity > availableStock) {
            throw new RuntimeException("Not enough stock! Available: " + availableStock + ", In cart: " + currentCartQuantity + ", Trying to add: " + item.getQuantity());
        }

        // Add or update cart
        if (existing.isPresent()) {
            CartItems old = existing.get();
            old.setQuantity(newTotalQuantity);
            System.out.println("✅ Updated cart quantity: " + currentCartQuantity + " -> " + newTotalQuantity);
            return repo.save(old);
        } else {
            System.out.println("✅ Added new item to cart with quantity: " + item.getQuantity());
            return repo.save(item);
        }
    }

    // Helper method to extract stock from product data
    private int getAvailableStock(Object productData, Long merchantId) {
        try {
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> product = (java.util.Map<String, Object>) productData;

            @SuppressWarnings("unchecked")
            java.util.List<java.util.Map<String, Object>> merchants =
                (java.util.List<java.util.Map<String, Object>>) product.get("merchants");

            if (merchants != null) {
                for (java.util.Map<String, Object> merchant : merchants) {
                    Object merchantIdObj = merchant.get("merchant_id");
                    int merchantIdInt = merchantIdObj instanceof Integer ? (Integer) merchantIdObj :
                                       Integer.parseInt(merchantIdObj.toString());

                    if (merchantIdInt == merchantId.intValue()) {
                        Object stockObj = merchant.get("stock");
                        return stockObj instanceof Integer ? (Integer) stockObj :
                               Integer.parseInt(stockObj.toString());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("⚠️ Error parsing product stock: " + e.getMessage());
        }
        return 0; // Default to 0 if can't find stock
    }

   
    public List<CartItems> getCartByUser(Long userId) {
        return repo.findByUserId(userId);
    }

    
    public void updateCart(CartItems updatedItem) {
        Optional<CartItems> existing = repo.findByUserIdAndProductIdAndMerchantId(
                updatedItem.getUserId(), updatedItem.getProductId(), updatedItem.getMerchantId());

        if (existing.isPresent()) {
            CartItems item = existing.get();
            item.setQuantity(updatedItem.getQuantity());
            item.setPrice(updatedItem.getPrice());
            repo.save(item);
        } else {
            throw new RuntimeException("Item not found in cart");
        }
    }

    
    @Transactional
    public void removeFromCart(Long userId, String productId, Long merchantId) {
        repo.deleteByUserIdAndProductIdAndMerchantId(userId, productId, merchantId);
    }

   
    @Transactional
    public void clearCart(Long userId) {
        repo.deleteByUserId(userId);
    }
}
