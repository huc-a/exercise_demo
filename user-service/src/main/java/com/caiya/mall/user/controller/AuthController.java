package com.caiya.mall.user.controller;

import com.caiya.mall.user.security.JwtUtil;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

import java.util.List;

/**
 * 注册/登录。密码只存 BCrypt 哈希（自带随机盐，同一密码每次哈希都不同），
 * 登录时用 matches 比对，数据库里永远没有明文。
 * 成功后签发 JWT，前端存下来，后续请求带 Authorization: Bearer &lt;token&gt;。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    /** 登录失败计数 key 前缀，完整 key = login:fail:{username}。 */
    private static final String LOGIN_FAIL_KEY_PREFIX = "login:fail:";
    /** 连续失败达到该次数后锁定。 */
    private static final int MAX_LOGIN_FAILURES = 5;
    /** 锁定/计数窗口时长。 */
    private static final Duration LOGIN_LOCK_DURATION = Duration.ofMinutes(10);

    private final JdbcTemplate jdbcTemplate;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthController(JdbcTemplate jdbcTemplate, JwtUtil jwtUtil, StringRedisTemplate redisTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
    }

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        String username = request.username().trim();
        String nickname = request.nickname() == null || request.nickname().isBlank()
                ? username : request.nickname().trim();
        try {
            jdbcTemplate.update(
                    "INSERT INTO t_user (username, password, nickname, role, status) VALUES (?, ?, ?, 'USER', 1)",
                    username, passwordEncoder.encode(request.password()), nickname);
        } catch (DuplicateKeyException e) {
            // t_user.username 有唯一约束，并发注册同名也会在这里被挡住
            throw new IllegalArgumentException("用户名已存在");
        }
        UserRow user = findByUsername(username);
        log.info("用户注册成功 userId={} username={}", user.id(), username);
        return toAuthResponse(user);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        String username = request.username().trim();
        String failKey = LOGIN_FAIL_KEY_PREFIX + username;
        // 防爆破：连续失败 5 次锁定 10 分钟，锁定期间直接 429，不查库不比对密码
        String failCount = redisTemplate.opsForValue().get(failKey);
        if (failCount != null && Long.parseLong(failCount) >= MAX_LOGIN_FAILURES) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "登录尝试过多，请10分钟后再试");
        }
        List<UserRow> list = jdbcTemplate.query(
                "SELECT id, username, password, nickname, role, COALESCE(status, 1) AS status FROM t_user WHERE username = ?",
                (rs, rowNum) -> new UserRow(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("password"),
                        rs.getString("nickname"),
                        rs.getString("role"),
                        rs.getInt("status")),
                username);
        // 用户不存在和密码错误返回同一句话，避免被人用来枚举哪些用户名已注册
        if (list.isEmpty() || !passwordEncoder.matches(request.password(), list.get(0).password())) {
            Long failures = redisTemplate.opsForValue().increment(failKey);
            // 每次失败都刷新 10 分钟窗口；达到 5 次后即进入锁定，窗口到期自动解锁
            redisTemplate.expire(failKey, LOGIN_LOCK_DURATION);
            log.warn("登录失败 username={} 连续失败次数={}", username, failures);
            throw new IllegalArgumentException("用户名或密码错误");
        }
        if (list.get(0).status() == 0) {
            log.warn("禁用账号尝试登录 username={}", username);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "账号已被禁用");
        }
        // 登录成功清零失败计数
        redisTemplate.delete(failKey);
        return toAuthResponse(list.get(0));
    }

    private UserRow findByUsername(String username) {
        return jdbcTemplate.queryForObject(
                "SELECT id, username, password, nickname, role, COALESCE(status, 1) AS status FROM t_user WHERE username = ?",
                (rs, rowNum) -> new UserRow(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("password"),
                        rs.getString("nickname"),
                        rs.getString("role"),
                        rs.getInt("status")),
                username);
    }

    private AuthResponse toAuthResponse(UserRow user) {
        String token = jwtUtil.createToken(user.id(), user.username(), user.role());
        return new AuthResponse(token,
                new UserInfo(user.id(), user.username(), user.nickname(), user.role()));
    }

    private record UserRow(Long id, String username, String password, String nickname, String role, Integer status) {
    }

    public record RegisterRequest(
            @NotBlank(message = "用户名不能为空")
            @Pattern(regexp = "^[A-Za-z0-9_]{3,20}$", message = "用户名需为3-20位字母、数字或下划线") String username,
            @NotBlank(message = "密码不能为空")
            @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,64}$", message = "密码至少8位且需包含字母和数字") String password,
            @Size(max = 32, message = "昵称最长32个字符") String nickname) {
    }

    public record LoginRequest(
            @NotBlank(message = "用户名不能为空") String username,
            @NotBlank(message = "密码不能为空") String password) {
    }

    public record UserInfo(Long id, String username, String nickname, String role) {
    }

    public record AuthResponse(String token, UserInfo user) {
    }
}
