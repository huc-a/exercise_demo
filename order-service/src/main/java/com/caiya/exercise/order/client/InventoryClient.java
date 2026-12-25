package com.caiya.exercise.order.client;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;

/**
 * 调用库存服务的 Feign 客户端。name 是 Nacos 里注册的服务名，
 * Feign 会通过负载均衡选一个实例发 HTTP 请求，不用写死 IP。
 *
 * DTO 在本模块内单独定义（不建 common 模块），字段和库存服务返回的 JSON 对齐即可。
 */
@FeignClient(name = "inventory-service")
public interface InventoryClient {

    /** 查商品，拿价格算订单金额。商品不存在时下游返回 404，Feign 抛 FeignException。 */
    @GetMapping("/api/products/{id}")
    ProductDto getProduct(@PathVariable("id") Long id);

    /** 扣库存。库存不足时下游返回 400，Feign 抛异常，触发 Seata 全局事务回滚。 */
    @PostMapping("/api/inventory/deduct")
    DeductResponse deduct(@RequestBody DeductRequest request);

    record ProductDto(Long id, String name, BigDecimal price, Integer stock) {
    }

    record DeductRequest(@NotNull Long productId, @NotNull @Min(1) Integer count) {
    }

    record DeductResponse(Long productId, Integer count, Boolean success) {
    }
}
