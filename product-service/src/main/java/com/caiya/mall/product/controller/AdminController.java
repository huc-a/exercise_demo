package com.caiya.mall.product.controller;

import com.caiya.mall.product.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台管理接口（/api/admin/** 已被 AuthInterceptor 校验为 ADMIN 角色）。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final ProductService productService;

    public AdminController(ProductService productService) {
        this.productService = productService;
    }

    /** 后台商品列表：含下架商品，可按 keyword 搜索。 */
    @GetMapping("/products")
    public ProductService.PageResponse<ProductService.ProductResponse> products(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword) {
        return productService.pageProducts(page, size, categoryId, keyword, false);
    }

    @PostMapping("/products")
    public ProductService.ProductResponse createProduct(
            @Valid @RequestBody ProductService.ProductRequest request) {
        return productService.createProduct(request);
    }

    @PutMapping("/products/{id}")
    public ProductService.ProductResponse updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductService.ProductRequest request) {
        return productService.updateProduct(id, request);
    }

    @DeleteMapping("/products/{id}")
    public Map<String, Boolean> deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
        return Map.of("success", true);
    }

    /** 后台评价列表，可按 keyword 搜索内容/用户名。 */
    @GetMapping("/reviews")
    public ProductService.PageResponse<ProductService.ReviewResponse> reviews(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword) {
        return productService.pageAdminReviews(page, size, keyword);
    }

    @DeleteMapping("/reviews/{id}")
    public Map<String, Boolean> deleteReview(@PathVariable Long id) {
        productService.deleteReview(id);
        return Map.of("success", true);
    }

    @PostMapping("/categories")
    public ProductService.CategoryResponse createCategory(
            @Valid @RequestBody ProductService.CategoryRequest request) {
        return productService.createCategory(request);
    }

    @PutMapping("/categories/{id}")
    public ProductService.CategoryResponse updateCategory(
            @PathVariable Long id,
            @Valid @RequestBody ProductService.CategoryRequest request) {
        return productService.updateCategory(id, request);
    }

    @DeleteMapping("/categories/{id}")
    public Map<String, Boolean> deleteCategory(@PathVariable Long id) {
        productService.deleteCategory(id);
        return Map.of("success", true);
    }
}
