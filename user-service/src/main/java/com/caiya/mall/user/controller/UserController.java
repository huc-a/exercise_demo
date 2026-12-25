package com.caiya.mall.user.controller;

import com.caiya.mall.user.security.AuthInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 登录后接口（/api/users/** 已被 AuthInterceptor 校验，
 * userId 由拦截器解析 token 后放进 request 属性）。
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    /** 用户通知在 Redis 里的 list key 前缀，完整 key = user:notifications:{userId}。 */
    public static final String NOTIFICATIONS_KEY_PREFIX = "user:notifications:";

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redisTemplate;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public UserController(JdbcTemplate jdbcTemplate, StringRedisTemplate redisTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.redisTemplate = redisTemplate;
    }

    /** 个人中心统计：基本信息 + 注册时间 + 地址数量。 */
    @GetMapping("/profile")
    public ProfileResponse profile(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.ATTR_USER_ID);
        List<ProfileResponse> list = jdbcTemplate.query(
                "SELECT u.id, u.username, u.nickname, u.role, u.create_time, "
                        + "(SELECT COUNT(*) FROM t_address a WHERE a.user_id = u.id) AS address_count "
                        + "FROM t_user u WHERE u.id = ?",
                (rs, rowNum) -> {
                    Timestamp createTime = rs.getTimestamp("create_time");
                    return new ProfileResponse(
                            rs.getLong("id"),
                            rs.getString("username"),
                            rs.getString("nickname"),
                            rs.getString("role"),
                            createTime == null ? null
                                    : createTime.toLocalDateTime().format(
                                            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")),
                            rs.getLong("address_count"));
                },
                userId);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户不存在，请重新登录");
        }
        return list.get(0);
    }

    public record ProfileResponse(Long id, String username, String nickname, String role,
                                  String createTime, Long addressCount) {
    }

    @GetMapping("/me")
    public AuthController.UserInfo me(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.ATTR_USER_ID);
        List<AuthController.UserInfo> list = jdbcTemplate.query(
                "SELECT id, username, nickname, role FROM t_user WHERE id = ?",
                (rs, rowNum) -> new AuthController.UserInfo(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("nickname"),
                        rs.getString("role")),
                userId);
        if (list.isEmpty()) {
            // token 还没过期但用户已被删，按未登录处理
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户不存在，请重新登录");
        }
        return list.get(0);
    }

    /**
     * 修改密码：校验旧密码，新密码走与注册相同的策略（至少8位且含字母和数字）。
     * 注意：已签发的 JWT 不会因改密失效（无状态 token），到期前仍可用；
     * 如需改密后强制下线，需另加 token 黑名单/版本号机制。
     */
    @PostMapping("/change-password")
    public Map<String, Boolean> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                               HttpServletRequest httpRequest) {
        Long userId = (Long) httpRequest.getAttribute(AuthInterceptor.ATTR_USER_ID);
        List<String> passwords = jdbcTemplate.queryForList(
                "SELECT password FROM t_user WHERE id = ?", String.class, userId);
        if (passwords.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户不存在，请重新登录");
        }
        if (!passwordEncoder.matches(request.oldPassword(), passwords.get(0))) {
            throw new IllegalArgumentException("旧密码不正确");
        }
        if (request.oldPassword().equals(request.newPassword())) {
            throw new IllegalArgumentException("新密码不能与旧密码相同");
        }
        jdbcTemplate.update("UPDATE t_user SET password = ? WHERE id = ?",
                passwordEncoder.encode(request.newPassword()), userId);
        return Map.of("success", true);
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "旧密码不能为空") String oldPassword,
            @NotBlank(message = "新密码不能为空")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,64}$", message = "密码至少8位且需包含字母和数字") String newPassword) {
    }

    /**
     * 最近 20 条通知（订单支付成功等），最新一条在最前面。
     * 通知由 OrderPaidListener 消费 RocketMQ 消息后 LPUSH 进 Redis。
     */
    @GetMapping("/notifications")
    public List<String> notifications(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute(AuthInterceptor.ATTR_USER_ID);
        List<String> list = redisTemplate.opsForList()
                .range(NOTIFICATIONS_KEY_PREFIX + userId, 0, 19);
        return list == null ? List.of() : list;
    }
}
