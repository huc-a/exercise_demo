package com.caiya.mall.user.listener;

import com.caiya.mall.user.controller.UserController;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 消费订单服务的 order-paid-topic 消息（JSON 含 orderId/userId/amount）。
 *
 * 真实项目这里会发短信/推送；练手版把消息原文 LPUSH 到
 * Redis list user:notifications:{userId}，前端调 GET /api/users/notifications
 * 就能看到，验证「支付成功 -> MQ -> 通知」异步链路通没通。
 */
@Component
@RocketMQMessageListener(topic = "order-paid-topic", consumerGroup = "user-notification-group")
public class OrderPaidListener implements RocketMQListener<String> {

    private static final Logger log = LoggerFactory.getLogger(OrderPaidListener.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public OrderPaidListener(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void onMessage(String message) {
        log.info("收到订单支付通知消息: {}", message);
        Long userId;
        try {
            JsonNode node = objectMapper.readTree(message);
            JsonNode userIdNode = node.path("userId");
            if (userIdNode.isMissingNode() || userIdNode.isNull()) {
                log.warn("支付通知消息缺少 userId，丢弃: {}", message);
                return;
            }
            // userId 可能是数字也可能是字符串，两种都兼容
            userId = userIdNode.isNumber() ? userIdNode.asLong()
                    : Long.valueOf(userIdNode.asText());
        } catch (Exception e) {
            // 消息格式坏了重试也不会好，打日志丢弃，避免毒消息堵住消费队列
            log.warn("支付通知消息解析失败，丢弃: {}", message, e);
            return;
        }
        String key = UserController.NOTIFICATIONS_KEY_PREFIX + userId;
        redisTemplate.opsForList().leftPush(key, message);
        // 只保留最近 200 条，防止 list 无限增长
        redisTemplate.opsForList().trim(key, 0, 199);
    }
}
