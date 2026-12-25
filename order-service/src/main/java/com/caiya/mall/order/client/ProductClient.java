package com.caiya.mall.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品服务内部接口（/internal/**）。
 * 内部接口不走网关，靠 X-Internal-Token 头防外部直连冒充；
 * Seata 的 XID 由 Seata 的 Feign 拦截器自动透传，扣/恢复库存会加入全局事务。
 */
@FeignClient(name = "mall-product-service")
public interface ProductClient {

    /** 批量查商品（下单时拿最新价格/上下架状态）。 */
    @PostMapping("/internal/products/batch")
    List<ProductInfo> batch(@RequestHeader("X-Internal-Token") String internalToken,
                            @RequestBody BatchRequest request);

    /** 批量扣库存，库存不足时下游返回 400，触发全局事务回滚。 */
    @PostMapping("/internal/products/deduct")
    void deduct(@RequestHeader("X-Internal-Token") String internalToken,
                @RequestBody StockRequest request);

    /** 批量恢复库存（取消订单时调用）。 */
    @PostMapping("/internal/products/restore")
    void restore(@RequestHeader("X-Internal-Token") String internalToken,
                 @RequestBody StockRequest request);

    record BatchRequest(List<Long> ids) {
    }

    record StockRequest(List<StockItem> items) {
    }

    record StockItem(long productId, int count) {
    }

    /**
     * status：1=上架，0=下架。categoryId/categoryName 供分类销售统计归类，
     * 下游未返回时为 null（Jackson 缺字段自动填 null），调用方需兜底。
     */
    record ProductInfo(long id, String name, BigDecimal price, int stock, String imageUrl, int status,
                       Long categoryId, String categoryName) {
    }
}
