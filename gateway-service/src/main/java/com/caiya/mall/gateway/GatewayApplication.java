package com.caiya.mall.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 商城网关：商城前台/后台的统一 API 入口（8090）。
 * 路由规则见 application.yml，鉴权由各业务服务自己做（校验 JWT）。
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
