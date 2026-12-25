package com.caiya.exercise.order.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 演示 Nacos 配置中心动态刷新。
 *
 * <p>把 nacos-config/order-service.yaml 的内容在 Nacos 控制台建为
 * dataId=order-service.yaml、group=DEFAULT_GROUP 并发布后，
 * 改 demo.greeting 再发布，不用重启服务，刷新这个接口就能看到新值。
 * @RefreshScope 让这个 Bean 在配置变更时被重建，从而读到新配置。
 */
@RestController
@RequestMapping("/api/orders")
@RefreshScope
public class ConfigDemoController {

    @Value("${demo.feature-enabled:false}")
    private boolean featureEnabled;

    @Value("${demo.greeting:hello from local application.yml}")
    private String greeting;

    @GetMapping("/config-demo")
    public Map<String, Object> configDemo() {
        return Map.of(
                "featureEnabled", featureEnabled,
                "greeting", greeting);
    }
}
