package com.caiya.exercise.inventory.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

/**
 * 商品查询 + 扣库存。
 *
 * 查询用 cache-aside 模式：先查 Redis，未命中查 MySQL 并回填缓存。
 * 扣库存后删缓存，让下一次查询拿到最新库存（删缓存而不是改缓存，避免并发写脏数据）。
 */
@RestController
public class ProductController {

    private static final Logger log = LoggerFactory.getLogger(ProductController.class);

    private static final String CACHE_KEY_PREFIX = "product:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ProductController(JdbcTemplate jdbcTemplate,
                             StringRedisTemplate redisTemplate,
                             ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/api/products/{id}")
    public ProductResponse getProduct(@PathVariable Long id) {
        String key = CACHE_KEY_PREFIX + id;

        // 1. 先查缓存，命中直接返回
        String cached = redisTemplate.opsForValue().get(key);
        if (cached != null) {
            try {
                log.debug("商品缓存命中 id={}", id);
                return objectMapper.readValue(cached, ProductResponse.class);
            } catch (JsonProcessingException e) {
                // 缓存内容损坏就删掉，走数据库重建
                log.warn("商品缓存解析失败，删除缓存 id={}", id, e);
                redisTemplate.delete(key);
            }
        }

        // 2. 未命中查数据库
        List<ProductResponse> list = jdbcTemplate.query(
                "SELECT id, name, price, stock FROM t_product WHERE id = ?",
                (rs, rowNum) -> new ProductResponse(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getBigDecimal("price"),
                        rs.getInt("stock")),
                id);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不存在: " + id);
        }
        ProductResponse product = list.get(0);

        // 3. 回填缓存，带 TTL 防止长期脏数据
        try {
            redisTemplate.opsForValue().set(key, objectMapper.writeValueAsString(product), CACHE_TTL);
        } catch (JsonProcessingException e) {
            log.warn("商品缓存回填失败 id={}", id, e);
        }
        return product;
    }

    /**
     * 扣库存。UPDATE 带 stock >= count 条件，一条 SQL 原子判断并扣减，
     * 不用先查后改，避免并发超卖。影响行数为 0 说明库存不足或商品不存在。
     *
     * @Transactional 让本地事务成立，Seata AT 模式才能生成 undo_log 支持回滚；
     * 全局事务的 XID 由订单服务通过 Feign 请求头自动传播过来。
     */
    @PostMapping("/api/inventory/deduct")
    @Transactional(rollbackFor = Exception.class)
    public DeductResponse deduct(@Valid @RequestBody DeductRequest request) {
        int rows = jdbcTemplate.update(
                "UPDATE t_product SET stock = stock - ? WHERE id = ? AND stock >= ?",
                request.count(), request.productId(), request.count());
        if (rows == 0) {
            throw new IllegalStateException("库存不足或商品不存在");
        }
        // 库存变了，删掉商品缓存；就算全局事务最终回滚，也只是下次查询多查一次数据库
        redisTemplate.delete(CACHE_KEY_PREFIX + request.productId());
        log.info("扣库存成功 productId={} count={}", request.productId(), request.count());
        return new DeductResponse(request.productId(), request.count(), true);
    }

    public record ProductResponse(Long id, String name, BigDecimal price, Integer stock) {
    }

    public record DeductRequest(
            @NotNull(message = "productId 不能为空") Long productId,
            @NotNull(message = "count 不能为空") @Min(value = 1, message = "count 必须大于 0") Integer count) {
    }

    public record DeductResponse(Long productId, Integer count, Boolean success) {
    }
}
