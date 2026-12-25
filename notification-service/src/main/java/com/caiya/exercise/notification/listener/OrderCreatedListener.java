package com.caiya.exercise.notification.listener;

import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 消费订单服务的 order-created-topic 消息。
 *
 * 真实项目这里会发短信/推送；练手版把消息存进 Redis list，
 * 这样能通过 GET /api/notifications 直接看到消费结果，验证异步链路通没通。
 */
@Component
@RocketMQMessageListener(topic = "order-created-topic", consumerGroup = "notification-consumer-group")
public class OrderCreatedListener implements RocketMQListener<String> {

    private static final Logger log = LoggerFactory.getLogger(OrderCreatedListener.class);

    /** Redis 里存通知记录的 list key，最新一条在最前面。 */
    public static final String NOTIFICATIONS_KEY = "notifications";

    private final StringRedisTemplate redisTemplate;

    public OrderCreatedListener(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void onMessage(String message) {
        log.info("收到下单通知消息: {}", message);
        redisTemplate.opsForList().leftPush(NOTIFICATIONS_KEY, message);
        // 只保留最近 200 条，防止 list 无限增长
        redisTemplate.opsForList().trim(NOTIFICATIONS_KEY, 0, 199);
    }
}
