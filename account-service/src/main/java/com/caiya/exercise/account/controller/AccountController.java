package com.caiya.exercise.account.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

/**
 * 账户查询 + 扣余额。
 */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {

    private static final Logger log = LoggerFactory.getLogger(AccountController.class);

    private final JdbcTemplate jdbcTemplate;

    public AccountController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/{userId}")
    public AccountResponse getAccount(@PathVariable Long userId) {
        List<AccountResponse> list = jdbcTemplate.query(
                "SELECT user_id, money FROM t_account WHERE user_id = ?",
                (rs, rowNum) -> new AccountResponse(rs.getLong("user_id"), rs.getBigDecimal("money")),
                userId);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "账户不存在: " + userId);
        }
        return list.get(0);
    }

    /**
     * 扣余额。UPDATE 带 money >= 扣款额 条件，一条 SQL 原子判断并扣减，
     * 影响行数为 0 说明余额不足或账户不存在，抛异常让订单服务触发全局回滚。
     *
     * @Transactional 让本地事务成立，Seata AT 模式才能生成 undo_log 支持回滚。
     */
    @PostMapping("/debit")
    @Transactional(rollbackFor = Exception.class)
    public DebitResponse debit(@Valid @RequestBody DebitRequest request) {
        int rows = jdbcTemplate.update(
                "UPDATE t_account SET money = money - ? WHERE user_id = ? AND money >= ?",
                request.money(), request.userId(), request.money());
        if (rows == 0) {
            throw new IllegalStateException("余额不足或账户不存在");
        }
        log.info("扣余额成功 userId={} money={}", request.userId(), request.money());
        return new DebitResponse(request.userId(), request.money(), true);
    }

    public record AccountResponse(Long userId, BigDecimal money) {
    }

    public record DebitRequest(
            @NotNull(message = "userId 不能为空") Long userId,
            @NotNull(message = "money 不能为空")
            @DecimalMin(value = "0.01", message = "扣款金额必须大于 0") BigDecimal money) {
    }

    public record DebitResponse(Long userId, BigDecimal money, Boolean success) {
    }
}
