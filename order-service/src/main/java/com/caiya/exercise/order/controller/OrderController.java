package com.caiya.exercise.order.controller;

import com.caiya.exercise.order.service.OrderService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 订单接口。下单成功后发 RocketMQ 消息通知下游（通知服务）。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private static final Logger log = LoggerFactory.getLogger(OrderController.class);

    /** 下单成功事件的 topic，通知服务订阅它。 */
    public static final String ORDER_CREATED_TOPIC = "order-created-topic";

    private final OrderService orderService;
    private final RocketMQTemplate rocketMQTemplate;
    private final ObjectMapper objectMapper;

    public OrderController(OrderService orderService,
                           RocketMQTemplate rocketMQTemplate,
                           ObjectMapper objectMapper) {
        this.orderService = orderService;
        this.rocketMQTemplate = rocketMQTemplate;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    public OrderService.OrderResponse createOrder(@Valid @RequestBody CreateOrderRequest request) {
        // service 方法返回时，Seata 全局事务已经提交完成
        OrderService.OrderResponse order =
                orderService.createOrder(request.userId(), request.productId(), request.count());

        // 消息必须在事务提交之后再发：如果在事务内发，事务随后回滚了，
        // 通知却已经发出去了，下游会收到一个根本不存在的订单的通知，无法撤回。
        sendOrderCreatedMessage(order);
        return order;
    }

    @GetMapping("/{id}")
    public OrderService.OrderResponse getOrder(@PathVariable Long id) {
        return orderService.getOrder(id);
    }

    private void sendOrderCreatedMessage(OrderService.OrderResponse order) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", order.id());
        payload.put("userId", order.userId());
        payload.put("productId", order.productId());
        payload.put("count", order.count());
        payload.put("money", order.money());
        try {
            String json = objectMapper.writeValueAsString(payload);
            rocketMQTemplate.syncSend(ORDER_CREATED_TOPIC, json);
            log.info("已发送下单消息 topic={} payload={}", ORDER_CREATED_TOPIC, json);
        } catch (JsonProcessingException e) {
            // 订单已经落库提交，消息序列化失败不应该让接口报错，只打日志
            log.error("下单消息序列化失败 orderId={}", order.id(), e);
        }
    }

    public record CreateOrderRequest(
            @NotNull(message = "userId 不能为空") Long userId,
            @NotNull(message = "productId 不能为空") Long productId,
            @NotNull(message = "count 不能为空") @Min(value = 1, message = "count 必须大于 0") Integer count) {
    }
}
