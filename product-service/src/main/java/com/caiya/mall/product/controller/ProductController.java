package com.caiya.mall.product.controller;

import com.caiya.mall.product.security.AuthInterceptor;
import com.caiya.mall.product.service.ProductService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 前台商品浏览接口，游客可访问；发表评价需登录（拦截器只校验写请求）。
 */
@RestController
@RequestMapping("/api")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/categories")
    public List<ProductService.CategoryResponse> categories() {
        return productService.listCategories();
    }

    @GetMapping("/products")
    public ProductService.PageResponse<ProductService.ProductResponse> products(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword) {
        return productService.pageProducts(page, size, categoryId, keyword, true);
    }

    @GetMapping("/products/{id}")
    public ProductService.ProductResponse productDetail(@PathVariable Long id) {
        return productService.getProductDetail(id);
    }

    /** 热门推荐：按销量倒序。注意须与 /products/{id} 区分，精确路径优先匹配。 */
    @GetMapping("/products/hot")
    public List<ProductService.ProductResponse> hotProducts(
            @RequestParam(defaultValue = "8") int limit) {
        return productService.hotProducts(limit);
    }

    /** 搜索建议：输入关键词返回最多 8 个商品名。 */
    @GetMapping("/products/suggest")
    public List<String> suggest(@RequestParam(required = false) String keyword) {
        return productService.suggestNames(keyword);
    }

    /** 商品评价列表 + 平均分，游客可看。 */
    @GetMapping("/products/{id}/reviews")
    public ProductService.ReviewPageResponse reviews(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return productService.pageReviews(id, page, size);
    }

    /** 发表评价（需登录，用户名取自 token）。 */
    @PostMapping("/products/{id}/reviews")
    public ProductService.ReviewResponse createReview(
            @PathVariable Long id,
            @Valid @RequestBody ProductService.ReviewRequest body,
            HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.ATTR_USER_ID);
        String username = (String) request.getAttribute(AuthInterceptor.ATTR_USERNAME);
        return productService.createReview(id, userId, username, body);
    }
}
