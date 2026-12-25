package com.caiya.mall.order.controller;

import com.caiya.mall.order.common.ApiException;
import com.caiya.mall.order.security.JwtUtil;
import com.caiya.mall.order.service.OrderService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商城前台订单接口（需登录，Authorization: Bearer &lt;JWT&gt;）。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    /** 支付成功事件 topic，下游（积分/通知等）可订阅。 */
    public static final String ORDER_PAID_TOPIC = "order-paid-topic";

    /** 幂等键 Redis 前缀，完整 key = order:idem:{userId}:{Idempotency-Key}，值 = orderId。 */
    private static final String IDEMPOTENCY_KEY_PREFIX = "order:idem:";
    private static final String IDEMPOTENCY_PENDING = "PENDING";
    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);

    private final OrderService orderService;
    private final JwtUtil jwtUtil;
    private final RocketMQTemplate rocketMQTemplate;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;

    public OrderController(OrderService orderService,
                           JwtUtil jwtUtil,
                           RocketMQTemplate rocketMQTemplate,
                           ObjectMapper objectMapper,
                           StringRedisTemplate redisTemplate) {
        this.orderService = orderService;
        this.jwtUtil = jwtUtil;
        this.rocketMQTemplate = rocketMQTemplate;
        this.objectMapper = objectMapper;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 下单：建订单 + 扣库存（Seata 全局事务），返回订单详情（状态 UNPAID）。
     * 支持可选请求头 Idempotency-Key：同一用户同一 key 在 24 小时内重复请求
     * 直接返回已创建订单，不重复建单/扣库存；不带头时行为不变。
     */
    @PostMapping
    public OrderService.OrderView create(@Valid @RequestBody CreateOrderRequest request,
                                         @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                         HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        List<OrderService.CreateItem> items = request.items().stream()
                .map(it -> new OrderService.CreateItem(it.productId(), it.count()))
                .toList();
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return orderService.createOrder(user.userId(), items,
                    request.receiverName(), request.receiverPhone(), request.receiverAddress(),
                    request.userCouponId());
        }
        if (idempotencyKey.length() > 128) {
            throw ApiException.badRequest("Idempotency-Key 过长");
        }
        String redisKey = IDEMPOTENCY_KEY_PREFIX + user.userId() + ":" + idempotencyKey.trim();
        // 先占位防并发重复提交：占位成功才真正建单；占位失败说明已有同 key 请求
        Boolean claimed = redisTemplate.opsForValue()
                .setIfAbsent(redisKey, IDEMPOTENCY_PENDING, IDEMPOTENCY_TTL);
        if (!Boolean.TRUE.equals(claimed)) {
            return awaitIdempotentOrder(redisKey, user.userId());
        }
        try {
            OrderService.OrderView order = orderService.createOrder(user.userId(), items,
                    request.receiverName(), request.receiverPhone(), request.receiverAddress(),
                    request.userCouponId());
            redisTemplate.opsForValue().set(redisKey, String.valueOf(order.id()), IDEMPOTENCY_TTL);
            return order;
        } catch (RuntimeException e) {
            // 建单失败释放占位，允许客户端用同一 key 重试
            redisTemplate.delete(redisKey);
            throw e;
        }
    }

    /** 同 key 请求已存在：等首个请求建单完成（最多约 5 秒）后返回该订单。 */
    private OrderService.OrderView awaitIdempotentOrder(String redisKey, long userId) {
        for (int i = 0; i < 50; i++) {
            String value = redisTemplate.opsForValue().get(redisKey);
            if (value != null && !IDEMPOTENCY_PENDING.equals(value)) {
                return orderService.getOrderForUser(Long.parseLong(value), userId, false);
            }
            if (value == null) {
                // 首个请求失败已释放占位，提示客户端重试
                throw ApiException.badRequest("订单处理失败，请重试");
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw ApiException.badRequest("订单处理中，请稍后重试");
            }
        }
        throw ApiException.badRequest("订单处理中，请稍后重试");
    }

    /** 我的订单列表（创建时间倒序）。 */
    @GetMapping
    public List<OrderService.OrderView> myOrders(HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        return orderService.listMyOrders(user.userId());
    }

    /** 订单详情（本人或管理员）。 */
    @GetMapping("/{id}")
    public OrderService.OrderView detail(@PathVariable long id, HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        return orderService.getOrderForUser(id, user.userId(), user.isAdmin());
    }

    /** 支付（模拟支付）：UNPAID -> PAID，事务提交后发 order-paid 消息。 */
    @PostMapping("/{id}/pay")
    public OrderService.OrderView pay(@PathVariable long id, HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        OrderService.OrderView order = orderService.pay(id, user.userId());
        // 消息必须在事务提交之后再发：service 方法返回时支付事务已提交。
        // 若在事务内发，事务回滚后下游会收到一个没付成的订单通知，无法撤回。
        sendOrderPaidMessage(order);
        return order;
    }

    /** 取消订单：UNPAID -> CANCELLED，恢复库存（Seata 全局事务）。 */
    @PostMapping("/{id}/cancel")
    public OrderService.OrderView cancel(@PathVariable long id, HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        return orderService.cancel(id, user.userId());
    }

    /** 申请退款：PAID/SHIPPED -> REFUNDING，等待后台审核。 */
    @PostMapping("/{id}/refund")
    public OrderService.OrderView refund(@PathVariable long id,
                                         @org.springframework.web.bind.annotation.RequestBody(required = false) RefundRequest request,
                                         HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        return orderService.applyRefund(id, user.userId(), request == null ? null : request.reason());
    }

    /** 订单时间线（本人或管理员）：下单/支付/发货/取消/退款节点。 */
    @GetMapping("/{id}/timeline")
    public List<OrderService.TimelineNode> timeline(@PathVariable long id, HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        return orderService.timeline(id, user.userId(), user.isAdmin());
    }

    public record RefundRequest(String reason) {
    }

    private void sendOrderPaidMessage(OrderService.OrderView order) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", order.id());
        payload.put("userId", order.userId());
        payload.put("amount", order.totalAmount());
        try {
            String json = objectMapper.writeValueAsString(payload);
            rocketMQTemplate.syncSend(ORDER_PAID_TOPIC, json);
            log.info("已发送支付成功消息 topic={} payload={}", ORDER_PAID_TOPIC, json);
        } catch (JsonProcessingException e) {
            // 订单已支付落库，消息序列化失败不让接口报错，只打日志
            log.error("支付消息序列化失败 orderId={}", order.id(), e);
        } catch (Exception e) {
            // MQ 暂时不可用也不回滚已完成的支付；生产环境应改本地消息表/事务消息保证最终一致
            log.error("支付消息发送失败 orderId={}", order.id(), e);
        }
    }

    public record CreateOrderRequest(
            @NotEmpty(message = "items 不能为空") List<@Valid Item> items,
            @NotBlank(message = "receiverName 不能为空") String receiverName,
            @NotBlank(message = "receiverPhone 不能为空") String receiverPhone,
            @NotBlank(message = "receiverAddress 不能为空") String receiverAddress,
            Long userCouponId) {

        public record Item(
                @NotNull(message = "productId 不能为空") Long productId,
                @NotNull(message = "count 不能为空") @Min(value = 1, message = "count 必须大于 0") Integer count) {
        }
    }
}
