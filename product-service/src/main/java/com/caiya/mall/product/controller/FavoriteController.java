package com.caiya.mall.product.controller;

import com.caiya.mall.product.security.AuthInterceptor;
import com.caiya.mall.product.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 商品收藏（/api/favorites/**，登录后可用，userId 取自 token）。
 * 收藏/取消都幂等：重复收藏、取消未收藏的商品都返回成功。
 */
@RestController
@RequestMapping("/api/favorites")
public class FavoriteController {

    private final ProductService productService;

    public FavoriteController(ProductService productService) {
        this.productService = productService;
    }

    /** 我的收藏分页（结构与商品分页一致）。 */
    @GetMapping
    public ProductService.PageResponse<ProductService.ProductResponse> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            HttpServletRequest request) {
        return productService.pageFavorites(currentUserId(request), page, size);
    }

    @PostMapping("/{productId}")
    public Map<String, Boolean> add(@PathVariable Long productId, HttpServletRequest request) {
        productService.addFavorite(currentUserId(request), productId);
        return Map.of("success", true);
    }

    @DeleteMapping("/{productId}")
    public Map<String, Boolean> remove(@PathVariable Long productId, HttpServletRequest request) {
        productService.removeFavorite(currentUserId(request), productId);
        return Map.of("success", true);
    }

    /** 查询某商品是否已收藏（详情页爱心状态）。 */
    @GetMapping("/check/{productId}")
    public Map<String, Boolean> check(@PathVariable Long productId, HttpServletRequest request) {
        return Map.of("favorited", productService.isFavorited(currentUserId(request), productId));
    }

    private Long currentUserId(HttpServletRequest request) {
        return (Long) request.getAttribute(AuthInterceptor.ATTR_USER_ID);
    }
}
