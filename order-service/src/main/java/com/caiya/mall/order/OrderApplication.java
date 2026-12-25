package com.caiya.mall.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 商城订单服务（8093）：下单/支付/取消/发货/统计。
 * 下单和取消订单是 Seata 全局事务的发起方，跨服务扣/恢复库存。
 */
@SpringBootApplication
@EnableFeignClients
public class OrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}
