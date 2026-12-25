package com.caiya.mall.product.controller;

import com.caiya.mall.product.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 内部接口（/internal/**，不走网关）：只供订单服务在内网调用，
 * 已被 InternalTokenInterceptor 校验 X-Internal-Token。
 */
@RestController
@RequestMapping("/internal/products")
public class InternalProductController {

    private final ProductService productService;

    public InternalProductController(ProductService productService) {
        this.productService = productService;
    }

    /** 下单扣库存：任一商品不足整批回滚，订单服务据此触发 Seata 全局回滚。 */
    @PostMapping("/deduct")
    public Map<String, Boolean> deduct(@Valid @RequestBody StockRequest request) {
        productService.deductStock(request.items());
        return Map.of("success", true);
    }

    /** 取消订单恢复库存。 */
    @PostMapping("/restore")
    public Map<String, Boolean> restore(@Valid @RequestBody StockRequest request) {
        productService.restoreStock(request.items());
        return Map.of("success", true);
    }

    /** 批量查价/查库存，下单前校验用。 */
    @PostMapping("/batch")
    public List<ProductService.BatchProductResponse> batch(@Valid @RequestBody BatchRequest request) {
        return productService.batchProducts(request.ids());
    }

    public record StockRequest(
            @NotEmpty(message = "items 不能为空") @Valid
            List<ProductService.StockItem> items) {
    }

    public record BatchRequest(
            @NotEmpty(message = "ids 不能为空")
            List<@NotNull(message = "ids 元素不能为空") Long> ids) {
    }
}
