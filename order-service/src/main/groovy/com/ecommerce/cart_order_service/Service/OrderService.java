package com.ecommerce.cart_order_service.Service;

import com.ecommerce.cart_order_service.Model.Order;
import com.ecommerce.cart_order_service.Repository.CartItemsRepository;
import com.ecommerce.cart_order_service.Repository.OrderRepository;
import com.ecommerce.cart_order_service.util.NotificationUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderService {
    @Autowired
    private  OrderRepository orderRepo;
    @Autowired
    private  CartItemsRepository cartRepo;
    @Autowired
    private  RestTemplate restTemplate;
    @Autowired
    private  NotificationUtil notificationUtil;

    @Value("${product.service.url}")
    private String productServiceUrl;

    @Transactional
    public Order placeOrder(Order order) {
        // Validate stock availability before placing order
        System.out.println("🔍 Validating stock for " + order.getItems().size() + " items...");

        order.getItems().forEach(item -> {
            try {
                // Fetch product to check current stock
                Object productData = restTemplate.getForObject(
                    productServiceUrl + "/products/" + item.getProductId(),
                    Object.class
                );

                int availableStock = getAvailableStock(productData, item.getMerchantId());
                System.out.println("📦 Product " + item.getProductId() + " - Available: " + availableStock + ", Ordering: " + item.getQuantity());

                if (item.getQuantity() > availableStock) {
                    throw new RuntimeException("Insufficient stock for product " + item.getProductId() +
                        ". Available: " + availableStock + ", Requested: " + item.getQuantity());
                }
            } catch (Exception e) {
                System.err.println("❌ Stock validation failed for product " + item.getProductId() + ": " + e.getMessage());
                throw new RuntimeException("Stock validation failed: " + e.getMessage());
            }
        });

        System.out.println("✅ Stock validation passed. Placing order...");

        // Save order
        Order savedOrder = orderRepo.save(order);

        // Clear cart
        cartRepo.deleteByUserId(order.getUserId());
        System.out.println("✅ Cleared cart for user ID: " + order.getUserId());

        // Update stock for each item
        order.getItems().forEach(item -> {
            try {
                Map<String, Object> stockUpdate = Map.of(
                        "productId", item.getProductId(),
                        "merchantId", item.getMerchantId(),
                        "quantity", item.getQuantity()
                );

                restTemplate.postForEntity(
                        productServiceUrl + "/products/updateStock",
                        stockUpdate,
                        Void.class
                );
                System.out.println("📦 Stock updated for " + item.getProductId());
            } catch (Exception e) {
                System.err.println("⚠ Could not update stock for product " + item.getProductId() + ": " + e.getMessage());
            }
        });

        notificationUtil.sendOrderConfirmation(order.getUserId(), savedOrder.getId(), savedOrder.getTotalAmount());
        return savedOrder;
    }

    // Helper method to extract stock from product data
    private int getAvailableStock(Object productData, String merchantIdStr) {
        try {
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> product = (java.util.Map<String, Object>) productData;

            @SuppressWarnings("unchecked")
            java.util.List<java.util.Map<String, Object>> merchants =
                (java.util.List<java.util.Map<String, Object>>) product.get("merchants");

            int merchantId = Integer.parseInt(merchantIdStr);

            if (merchants != null) {
                for (java.util.Map<String, Object> merchant : merchants) {
                    Object merchantIdObj = merchant.get("merchant_id");
                    int merchantIdInt = merchantIdObj instanceof Integer ? (Integer) merchantIdObj :
                                       Integer.parseInt(merchantIdObj.toString());

                    if (merchantIdInt == merchantId) {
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

    public List<Order> getOrdersByUser(Long userId) {
        return orderRepo.findByUserId(userId);
    }
}
