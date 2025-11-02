package com.ecommerce.cart_order_service.Service;

import com.ecommerce.cart_order_service.Model.CartItems;
import com.ecommerce.cart_order_service.Repository.CartItemsRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;
import java.util.List;

@Service
public class CartService {
    @Autowired
    private  CartItemsRepository repo;
    @Autowired
    private RestTemplate rest;

    @Value("${product.service.url}")
    private String productServiceUrl;

    public CartService(CartItemsRepository repo, RestTemplate rest) {
        this.repo = repo;
        this.rest = rest;
    }

    public List<CartItems> getCartByUser(Long userId) {
        return repo.findByUserId(userId);
    }

    public CartItems addToCart(CartItems item) {
       
        try {
            rest.getForObject(productServiceUrl + "/products/" + item.getProductId(), Object.class);
        } catch (Exception e) {
            throw new RuntimeException("Product not found");
        }

      
        var existing = repo.findByUserIdAndProductIdAndMerchantId(
                item.getUserId(), item.getProductId(), item.getMerchantId());

        if (existing.isPresent()) {
            CartItems old = existing.get();
            old.setQuantity(old.getQuantity() + item.getQuantity());
            return repo.save(old);
        } else {
            return repo.save(item);
        }
    }

    @Transactional
    public void removeFromCart(Long userId, String productId, Long merchantId) {
        repo.deleteByUserIdAndProductIdAndMerchantId(userId, productId, merchantId);
    }

    @Transactional
    public void clearCart(Long userId) {
        List<CartItems> items = repo.findByUserId(userId);
        repo.deleteAll(items);
    }
}
