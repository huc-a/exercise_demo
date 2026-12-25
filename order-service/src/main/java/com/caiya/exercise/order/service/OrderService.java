package com.caiya.exercise.order.service;

import com.caiya.exercise.order.client.AccountClient;
import com.caiya.exercise.order.client.InventoryClient;
import io.seata.spring.annotation.GlobalTransactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;

/**
 * 下单编排：查商品算价 -> 落订单 -> 扣库存 -> 扣余额 -> 订单置为已支付。
 *
 * 这几步跨了三个服务、三个数据库，靠 Seata 全局事务保证一致性：
 * 任意一步失败（比如余额不足，下游返回 400，Feign 抛异常），
 * 已经扣掉的库存和已经插入的订单都会被自动回滚。
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final JdbcTemplate jdbcTemplate;
    private final InventoryClient inventoryClient;
    private final AccountClient accountClient;

    public OrderService(JdbcTemplate jdbcTemplate,
                        InventoryClient inventoryClient,
                        AccountClient accountClient) {
        this.jdbcTemplate = jdbcTemplate;
        this.inventoryClient = inventoryClient;
        this.accountClient = accountClient;
    }

    /**
     * @GlobalTransactional 开启 Seata 全局事务：方法正常返回则全局提交，
     * 抛异常则通知各分支回滚。同时加 @Transactional 是因为 Seata AT 模式
     * 需要本地事务来生成 undo_log，JdbcTemplate 的写操作必须在本地事务里执行。
     */
    @GlobalTransactional(name = "create-order", rollbackFor = Exception.class)
    @Transactional(rollbackFor = Exception.class)
    public OrderResponse createOrder(Long userId, Long productId, int count) {
        // 1. 查商品拿价格（只读查询，不参与事务回滚）
        InventoryClient.ProductDto product = inventoryClient.getProduct(productId);
        BigDecimal money = product.price()
                .multiply(BigDecimal.valueOf(count))
                .setScale(2, RoundingMode.HALF_UP);

        // 2. 先落订单，状态 CREATED，拿到自增 id
        Long orderId = insertOrder(userId, productId, count, money);

        // 3. 扣库存、扣余额：下游失败会抛 FeignException，触发全局回滚
        inventoryClient.deduct(new InventoryClient.DeductRequest(productId, count));
        accountClient.debit(new AccountClient.DebitRequest(userId, money));

        // 4. 全部成功，订单置为已支付
        jdbcTemplate.update("UPDATE t_order SET status = 'PAID' WHERE id = ?", orderId);

        log.info("下单成功 orderId={} userId={} productId={} count={} money={}",
                orderId, userId, productId, count, money);
        return new OrderResponse(orderId, userId, productId, count, money, "PAID");
    }

    public OrderResponse getOrder(Long id) {
        List<OrderResponse> list = jdbcTemplate.query(
                "SELECT id, user_id, product_id, `count`, money, status FROM t_order WHERE id = ?",
                (rs, rowNum) -> new OrderResponse(
                        rs.getLong("id"),
                        rs.getLong("user_id"),
                        rs.getLong("product_id"),
                        rs.getInt("count"),
                        rs.getBigDecimal("money"),
                        rs.getString("status")),
                id);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "订单不存在: " + id);
        }
        return list.get(0);
    }

    private Long insertOrder(Long userId, Long productId, int count, BigDecimal money) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO t_order (user_id, product_id, `count`, money, status) VALUES (?, ?, ?, ?, 'CREATED')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setLong(2, productId);
            ps.setInt(3, count);
            ps.setBigDecimal(4, money);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("订单插入失败，未拿到自增 id");
        }
        return key.longValue();
    }

    public record OrderResponse(Long id, Long userId, Long productId,
                                Integer count, BigDecimal money, String status) {
    }
}
