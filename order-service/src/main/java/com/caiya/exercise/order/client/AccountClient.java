package com.caiya.exercise.order.client;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.math.BigDecimal;

/**
 * 调用账户服务的 Feign 客户端，name 是 Nacos 里注册的服务名。
 */
@FeignClient(name = "account-service")
public interface AccountClient {

    /** 扣余额。余额不足时下游返回 400，Feign 抛异常，触发 Seata 全局事务回滚。 */
    @PostMapping("/api/accounts/debit")
    DebitResponse debit(@RequestBody DebitRequest request);

    record DebitRequest(@NotNull Long userId,
                        @NotNull @DecimalMin(value = "0.01", message = "扣款金额必须大于 0") BigDecimal money) {
    }

    record DebitResponse(Long userId, BigDecimal money, Boolean success) {
    }
}
