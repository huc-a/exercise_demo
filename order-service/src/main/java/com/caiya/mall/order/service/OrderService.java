package com.caiya.mall.order.service;

import com.caiya.mall.order.client.ProductClient;
import com.caiya.mall.order.common.ApiException;
import io.seata.spring.annotation.GlobalTransactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 订单核心逻辑。下单/取消是 Seata 全局事务：
 * 本地建订单（mall_order_db）+ 远程扣/恢复库存（mall_product_db）要么全成、要么全回滚。
 * 注意 @GlobalTransactional 必须配 @Transactional，否则 JdbcTemplate 写操作不在本地事务里，
 * Seata AT 模式生成不了 undo_log。
 */
@Service
public class OrderService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter ORDER_NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final JdbcTemplate jdbc;
    private final ProductClient productClient;
    private final CouponService couponService;
    private final String internalToken;

    public OrderService(JdbcTemplate jdbc,
                        ProductClient productClient,
                        CouponService couponService,
                        @Value("${internal.token}") String internalToken) {
        this.jdbc = jdbc;
        this.productClient = productClient;
        this.couponService = couponService;
        this.internalToken = internalToken;
    }

    // ---------- DTO ----------

    public record CreateItem(long productId, int count) {
    }

    public record OrderItemView(long productId, String productName, BigDecimal price, int count, String imageUrl) {
    }

    /**
     * 订单视图。totalAmount 为实付金额，originalAmount 为优惠前金额，
     * discountAmount 为优惠金额（original = total + discount）。
     */
    public record OrderView(long id, String orderNo, long userId, BigDecimal totalAmount, String status,
                            String receiverName, String receiverPhone, String receiverAddress,
                            String createTime, String payTime, List<OrderItemView> items,
                            BigDecimal discountAmount, BigDecimal originalAmount,
                            Long userCouponId, String refundReason) {
    }

    /** 订单时间线节点。 */
    public record TimelineNode(String status, String label, String time) {
    }

    /** 近7天趋势单日数据。 */
    public record TrendView(String date, long orderCount, BigDecimal amount) {
    }

    /** 按分类销售额。 */
    public record CategorySalesView(String categoryName, BigDecimal amount, long orderCount) {
    }

    public record PageView(long total, List<OrderView> records) {
    }

    public record StatsView(long orderCount, long paidOrderCount, BigDecimal totalAmount) {
    }

    // ---------- 下单 ----------

    /**
     * 下单（可用券）：userCouponId 可空。优惠金额由服务端按券规则计算，
     * total_amount 存实付；标记优惠券 USED 与建单同事务，扣库存走 Seata 全局事务。
     */
    @GlobalTransactional(name = "mall-create-order", rollbackFor = Exception.class)
    @Transactional(rollbackFor = Exception.class)
    public OrderView createOrder(long userId, List<CreateItem> items,
                                 String receiverName, String receiverPhone, String receiverAddress,
                                 Long userCouponId) {
        // 同一商品出现多次时合并数量，避免扣库存和明细对不上
        Map<Long, Integer> merged = new LinkedHashMap<>();
        for (CreateItem item : items) {
            if (item.count() <= 0) {
                throw ApiException.badRequest("购买数量必须大于 0");
            }
            merged.merge(item.productId(), item.count(), Integer::sum);
        }

        // 查商品拿最新价格（价格以服务端为准，不信前端传的）
        List<ProductClient.ProductInfo> products =
                productClient.batch(internalToken, new ProductClient.BatchRequest(new ArrayList<>(merged.keySet())));
        Map<Long, ProductClient.ProductInfo> productMap = products.stream()
                .collect(Collectors.toMap(ProductClient.ProductInfo::id, Function.identity()));

        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> e : merged.entrySet()) {
            ProductClient.ProductInfo p = productMap.get(e.getKey());
            if (p == null) {
                throw ApiException.badRequest("商品不存在: " + e.getKey());
            }
            if (p.status() != 1) {
                throw ApiException.badRequest("商品已下架: " + p.name());
            }
            total = total.add(p.price().multiply(BigDecimal.valueOf(e.getValue())));
        }

        // 用券：校验归属/状态/有效期/门槛并算优惠，实付 = 原价 - 优惠（不为负）
        BigDecimal discountAmount = BigDecimal.ZERO;
        if (userCouponId != null) {
            discountAmount = couponService.validateForOrder(userId, userCouponId, total).discountAmount();
        }
        BigDecimal totalAmount = total.subtract(discountAmount).max(BigDecimal.ZERO);
        BigDecimal finalDiscount = discountAmount;
        String orderNo = generateOrderNo();
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(conn -> {
            PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO t_order (order_no, user_id, total_amount, discount_amount, user_coupon_id, status, receiver_name, receiver_phone, receiver_address) "
                            + "VALUES (?, ?, ?, ?, ?, 'UNPAID', ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, orderNo);
            ps.setLong(2, userId);
            ps.setBigDecimal(3, totalAmount);
            ps.setBigDecimal(4, finalDiscount);
            if (userCouponId == null) {
                ps.setNull(5, java.sql.Types.BIGINT);
            } else {
                ps.setLong(5, userCouponId);
            }
            ps.setString(6, receiverName);
            ps.setString(7, receiverPhone);
            ps.setString(8, receiverAddress);
            return ps;
        }, keyHolder);
        long orderId = keyHolder.getKey().longValue();

        // 标记优惠券已使用（条件更新防并发重复用券，失败回滚整单）
        if (userCouponId != null) {
            couponService.markUsed(userCouponId, orderId);
        }

        for (Map.Entry<Long, Integer> e : merged.entrySet()) {
            ProductClient.ProductInfo p = productMap.get(e.getKey());
            jdbc.update("INSERT INTO t_order_item (order_id, product_id, product_name, price, count, image_url) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    orderId, p.id(), p.name(), p.price(), e.getValue(), p.imageUrl());
        }

        // 扣库存（加入全局事务；库存不足下游抛 400，订单和明细一起回滚）
        List<ProductClient.StockItem> stockItems = merged.entrySet().stream()
                .map(e -> new ProductClient.StockItem(e.getKey(), e.getValue()))
                .toList();
        productClient.deduct(internalToken, new ProductClient.StockRequest(stockItems));

        return getOrderDetail(orderId);
    }

    // ---------- 查询 ----------

    /** 我的订单列表。练习项目用 N+1 查明细（每单一次查 items），量大时应改成批量查询。 */
    public List<OrderView> listMyOrders(long userId) {
        List<Long> ids = jdbc.queryForList(
                "SELECT id FROM t_order WHERE user_id = ? ORDER BY create_time DESC, id DESC",
                Long.class, userId);
        return ids.stream().map(this::getOrderDetail).toList();
    }

    public OrderView getOrderForUser(long orderId, long userId, boolean admin) {
        OrderView order = getOrderDetail(orderId);
        if (!admin && order.userId() != userId) {
            throw ApiException.forbidden("无权查看该订单");
        }
        return order;
    }

    public OrderView getOrderDetail(long orderId) {
        List<OrderView> rows = jdbc.query(
                "SELECT id, order_no, user_id, total_amount, discount_amount, user_coupon_id, refund_reason, status, "
                        + "receiver_name, receiver_phone, receiver_address, create_time, pay_time FROM t_order WHERE id = ?",
                (rs, i) -> new OrderView(
                        rs.getLong("id"),
                        rs.getString("order_no"),
                        rs.getLong("user_id"),
                        rs.getBigDecimal("total_amount"),
                        rs.getString("status"),
                        rs.getString("receiver_name"),
                        rs.getString("receiver_phone"),
                        rs.getString("receiver_address"),
                        formatTime(rs.getTimestamp("create_time")),
                        formatTime(rs.getTimestamp("pay_time")),
                        List.of(),
                        rs.getBigDecimal("discount_amount") == null ? BigDecimal.ZERO : rs.getBigDecimal("discount_amount"),
                        rs.getBigDecimal("total_amount").add(
                                rs.getBigDecimal("discount_amount") == null ? BigDecimal.ZERO : rs.getBigDecimal("discount_amount")),
                        rs.getObject("user_coupon_id") == null ? null : rs.getLong("user_coupon_id"),
                        rs.getString("refund_reason")),
                orderId);
        if (rows.isEmpty()) {
            throw ApiException.notFound("订单不存在");
        }
        OrderView base = rows.get(0);
        List<OrderItemView> items = jdbc.query(
                "SELECT product_id, product_name, price, count, image_url FROM t_order_item WHERE order_id = ? ORDER BY id",
                (rs, i) -> new OrderItemView(
                        rs.getLong("product_id"),
                        rs.getString("product_name"),
                        rs.getBigDecimal("price"),
                        rs.getInt("count"),
                        rs.getString("image_url")),
                orderId);
        return new OrderView(base.id(), base.orderNo(), base.userId(), base.totalAmount(), base.status(),
                base.receiverName(), base.receiverPhone(), base.receiverAddress(),
                base.createTime(), base.payTime(), items,
                base.discountAmount(), base.originalAmount(), base.userCouponId(), base.refundReason());
    }

    // ---------- 状态流转 ----------

    /** 支付：UNPAID -> PAID。纯本地事务，MQ 消息由 controller 在本方法返回（事务提交）后发。 */
    @Transactional(rollbackFor = Exception.class)
    public OrderView pay(long orderId, long userId) {
        OrderView order = getOrderForUser(orderId, userId, false);
        if (!"UNPAID".equals(order.status())) {
            throw ApiException.badRequest("订单状态为 " + order.status() + "，不能支付");
        }
        int updated = jdbc.update(
                "UPDATE t_order SET status = 'PAID', pay_time = NOW() WHERE id = ? AND status = 'UNPAID'", orderId);
        if (updated == 0) {
            throw ApiException.badRequest("订单状态已变更，不能支付");
        }
        return getOrderDetail(orderId);
    }

    /** 取消：UNPAID -> CANCELLED，并恢复库存（全局事务，恢复失败则取消也回滚）。 */
    @GlobalTransactional(name = "mall-cancel-order", rollbackFor = Exception.class)
    @Transactional(rollbackFor = Exception.class)
    public OrderView cancel(long orderId, long userId) {
        OrderView order = getOrderForUser(orderId, userId, false);
        if (!"UNPAID".equals(order.status())) {
            throw ApiException.badRequest("订单状态为 " + order.status() + "，不能取消");
        }
        int updated = jdbc.update(
                "UPDATE t_order SET status = 'CANCELLED' WHERE id = ? AND status = 'UNPAID'", orderId);
        if (updated == 0) {
            throw ApiException.badRequest("订单状态已变更，不能取消");
        }
        List<ProductClient.StockItem> stockItems = order.items().stream()
                .map(it -> new ProductClient.StockItem(it.productId(), it.count()))
                .toList();
        productClient.restore(internalToken, new ProductClient.StockRequest(stockItems));
        // 退回优惠券（同事务，恢复库存失败时券也不会被退）
        couponService.returnCoupon(order.userCouponId());
        return getOrderDetail(orderId);
    }

    /** 发货（管理端）：PAID -> SHIPPED。 */
    @Transactional(rollbackFor = Exception.class)
    public OrderView ship(long orderId) {
        OrderView order = getOrderDetail(orderId);
        if (!"PAID".equals(order.status())) {
            throw ApiException.badRequest("订单状态为 " + order.status() + "，不能发货");
        }
        int updated = jdbc.update(
                "UPDATE t_order SET status = 'SHIPPED' WHERE id = ? AND status = 'PAID'", orderId);
        if (updated == 0) {
            throw ApiException.badRequest("订单状态已变更，不能发货");
        }
        return getOrderDetail(orderId);
    }


    // ---------- 退款 ----------

    /**
     * 申请退款：PAID/SHIPPED -> REFUNDING。
     * 退款前状态以 "[PAID] 原因" 前缀存进 refund_reason，拒绝时据此恢复原状态
     * （毕设简化方案；生产应加独立字段或订单状态流水表）。
     */
    @Transactional(rollbackFor = Exception.class)
    public OrderView applyRefund(long orderId, long userId, String reason) {
        OrderView order = getOrderForUser(orderId, userId, false);
        if (!"PAID".equals(order.status()) && !"SHIPPED".equals(order.status())) {
            throw ApiException.badRequest("订单状态为 " + order.status() + "，不能申请退款");
        }
        String stored = "[" + order.status() + "] " + (reason == null ? "" : reason.trim());
        int updated = jdbc.update(
                "UPDATE t_order SET status = 'REFUNDING', refund_reason = ? WHERE id = ? AND status = ?",
                stored, orderId, order.status());
        if (updated == 0) {
            throw ApiException.badRequest("订单状态已变更，不能申请退款");
        }
        return getOrderDetail(orderId);
    }

    /** 同意退款（管理端）：REFUNDING -> REFUNDED，恢复库存并退回优惠券（全局事务）。 */
    @GlobalTransactional(name = "mall-refund-order", rollbackFor = Exception.class)
    @Transactional(rollbackFor = Exception.class)
    public OrderView approveRefund(long orderId) {
        OrderView order = getOrderDetail(orderId);
        if (!"REFUNDING".equals(order.status())) {
            throw ApiException.badRequest("订单状态为 " + order.status() + "，不在退款中");
        }
        int updated = jdbc.update(
                "UPDATE t_order SET status = 'REFUNDED' WHERE id = ? AND status = 'REFUNDING'", orderId);
        if (updated == 0) {
            throw ApiException.badRequest("订单状态已变更");
        }
        List<ProductClient.StockItem> stockItems = order.items().stream()
                .map(it -> new ProductClient.StockItem(it.productId(), it.count()))
                .toList();
        productClient.restore(internalToken, new ProductClient.StockRequest(stockItems));
        couponService.returnCoupon(order.userCouponId());
        return getOrderDetail(orderId);
    }

    /** 拒绝退款（管理端）：REFUNDING -> 退款前状态（从 refund_reason 前缀解析，解析失败回 PAID）。 */
    @Transactional(rollbackFor = Exception.class)
    public OrderView rejectRefund(long orderId) {
        OrderView order = getOrderDetail(orderId);
        if (!"REFUNDING".equals(order.status())) {
            throw ApiException.badRequest("订单状态为 " + order.status() + "，不在退款中");
        }
        String prev = "PAID";
        String reason = order.refundReason();
        if (reason != null && reason.startsWith("[SHIPPED]")) {
            prev = "SHIPPED";
        }
        int updated = jdbc.update(
                "UPDATE t_order SET status = ?, refund_reason = NULL WHERE id = ? AND status = 'REFUNDING'",
                prev, orderId);
        if (updated == 0) {
            throw ApiException.badRequest("订单状态已变更");
        }
        return getOrderDetail(orderId);
    }

    // ---------- 时间线 ----------

    /**
     * 订单时间线：由 create_time/pay_time 与当前状态推导已到达节点。
     * 无独立状态流水表，发货/完成/取消/退款节点无精确时间，time 为 null。
     */
    public List<TimelineNode> timeline(long orderId, long userId, boolean admin) {
        OrderView order = getOrderForUser(orderId, userId, admin);
        List<TimelineNode> nodes = new ArrayList<>();
        nodes.add(new TimelineNode("CREATED", "下单", order.createTime()));
        String status = order.status();
        if ("CANCELLED".equals(status)) {
            nodes.add(new TimelineNode("CANCELLED", "已取消", null));
            return nodes;
        }
        if (order.payTime() != null || !"UNPAID".equals(status)) {
            nodes.add(new TimelineNode("PAID", "支付成功", order.payTime()));
        }
        if ("SHIPPED".equals(status)) {
            nodes.add(new TimelineNode("SHIPPED", "已发货", null));
        }
        if ("REFUNDING".equals(status) || "REFUNDED".equals(status)) {
            nodes.add(new TimelineNode("REFUNDING", "申请退款", null));
        }
        if ("REFUNDED".equals(status)) {
            nodes.add(new TimelineNode("REFUNDED", "退款成功", null));
        }
        return nodes;
    }

    // ---------- 管理端 ----------

    public PageView listAdminOrders(String status, int page, int size) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        boolean filter = status != null && !status.isBlank();

        Long total = filter
                ? jdbc.queryForObject("SELECT COUNT(*) FROM t_order WHERE status = ?", Long.class, status)
                : jdbc.queryForObject("SELECT COUNT(*) FROM t_order", Long.class);
        List<Long> ids = filter
                ? jdbc.queryForList("SELECT id FROM t_order WHERE status = ? ORDER BY create_time DESC, id DESC LIMIT ? OFFSET ?",
                        Long.class, status, safeSize, (safePage - 1) * safeSize)
                : jdbc.queryForList("SELECT id FROM t_order ORDER BY create_time DESC, id DESC LIMIT ? OFFSET ?",
                        Long.class, safeSize, (safePage - 1) * safeSize);
        List<OrderView> records = ids.stream().map(this::getOrderDetail).toList();
        return new PageView(total == null ? 0 : total, records);
    }

    public StatsView stats() {
        Long orderCount = jdbc.queryForObject("SELECT COUNT(*) FROM t_order", Long.class);
        Long paidOrderCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_order WHERE status IN ('PAID', 'SHIPPED')", Long.class);
        BigDecimal totalAmount = jdbc.queryForObject(
                "SELECT COALESCE(SUM(total_amount), 0) FROM t_order WHERE status IN ('PAID', 'SHIPPED')",
                BigDecimal.class);
        return new StatsView(
                orderCount == null ? 0 : orderCount,
                paidOrderCount == null ? 0 : paidOrderCount,
                totalAmount == null ? BigDecimal.ZERO : totalAmount);
    }


    /** 近7天订单趋势（含今天），无订单的日期补 0；amount 为实付金额合计（不含已取消/已退款）。 */
    public List<TrendView> statsTrend() {
        Map<String, TrendView> byDate = new LinkedHashMap<>();
        jdbc.query(
                "SELECT DATE(create_time) AS d, COUNT(*) AS c, "
                        + "COALESCE(SUM(CASE WHEN status IN ('PAID','SHIPPED','REFUNDING') THEN total_amount ELSE 0 END), 0) AS amt "
                        + "FROM t_order WHERE create_time >= DATE_SUB(CURDATE(), INTERVAL 6 DAY) GROUP BY DATE(create_time)",
                rs -> {
                    byDate.put(rs.getDate("d").toLocalDate().toString(),
                            new TrendView(rs.getDate("d").toLocalDate().toString(),
                                    rs.getLong("c"), rs.getBigDecimal("amt")));
                });
        List<TrendView> result = new ArrayList<>();
        java.time.LocalDate today = java.time.LocalDate.now();
        for (int i = 6; i >= 0; i--) {
            String date = today.minusDays(i).toString();
            result.add(byDate.getOrDefault(date, new TrendView(date, 0, BigDecimal.ZERO)));
        }
        return result;
    }

    /**
     * 按分类销售额。order_item 无分类字段且跨库不能 join：
     * 先按 product_id 聚合销售额，再 Feign batch 查商品分类名归类；
     * batch 未返回分类名时以商品名作为类目名兜底（保证数据不丢）。
     * 只统计已支付类订单（PAID/SHIPPED/REFUNDING），金额按明细快照价*数量。
     */
    public List<CategorySalesView> statsCategories() {
        record Agg(long productId, String productName, BigDecimal amount, long orderCount) {
        }
        List<Agg> aggs = jdbc.query(
                "SELECT i.product_id, MAX(i.product_name) AS pname, SUM(i.price * i.count) AS amt, "
                        + "COUNT(DISTINCT i.order_id) AS oc FROM t_order_item i "
                        + "JOIN t_order o ON o.id = i.order_id "
                        + "WHERE o.status IN ('PAID', 'SHIPPED', 'REFUNDING') GROUP BY i.product_id",
                (rs, i) -> new Agg(rs.getLong("product_id"), rs.getString("pname"),
                        rs.getBigDecimal("amt"), rs.getLong("oc")));
        if (aggs.isEmpty()) {
            return List.of();
        }
        Map<Long, String> categoryByProduct = new LinkedHashMap<>();
        try {
            List<ProductClient.ProductInfo> products = productClient.batch(internalToken,
                    new ProductClient.BatchRequest(aggs.stream().map(Agg::productId).toList()));
            for (ProductClient.ProductInfo p : products) {
                if (p.categoryName() != null && !p.categoryName().isBlank()) {
                    categoryByProduct.put(p.id(), p.categoryName());
                }
            }
        } catch (Exception e) {
            // 商品服务不可用时降级按商品名聚合，统计接口不整体失败
        }
        Map<String, CategorySalesView> merged = new LinkedHashMap<>();
        for (Agg agg : aggs) {
            String category = categoryByProduct.getOrDefault(agg.productId(), agg.productName());
            merged.merge(category,
                    new CategorySalesView(category, agg.amount(), agg.orderCount()),
                    (a, b) -> new CategorySalesView(category,
                            a.amount().add(b.amount()), a.orderCount() + b.orderCount()));
        }
        return merged.values().stream()
                .sorted((a, b) -> b.amount().compareTo(a.amount()))
                .toList();
    }

    // ---------- 工具 ----------

    /** 订单号：时间戳 + 6 位随机数，靠唯一索引兜底防重。 */
    private String generateOrderNo() {
        return "M" + LocalDateTime.now().format(ORDER_NO_FMT)
                + String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
    }

    private String formatTime(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime().format(TIME_FMT);
    }
}
