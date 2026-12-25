package com.caiya.exercise.notification.controller;

import com.caiya.exercise.notification.listener.OrderCreatedListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 查询最近收到的通知记录，用来验证 RocketMQ 消费链路。
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final StringRedisTemplate redisTemplate;

    public NotificationController(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /** 返回最近 20 条通知（Redis list 头部就是最新的一条）。 */
    @GetMapping
    public List<String> listNotifications() {
        List<String> list = redisTemplate.opsForList()
                .range(OrderCreatedListener.NOTIFICATIONS_KEY, 0, 19);
        return list != null ? list : List.of();
    }
}
