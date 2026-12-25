package com.caiya.mall.user.controller;

import com.caiya.mall.user.security.AuthInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 管理员用户管理（/api/admin/users，已被 AuthInterceptor 校验为 ADMIN）。
 * 可查看用户列表、禁用/启用普通用户；不能禁用自己，也不能禁用管理员账号，
 * 避免把后台锁死。禁用后该用户无法再登录（已签发 token 到期前仍有效，
 * 如需立即踢下线需另加 token 黑名单）。
 */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private static final Logger log = LoggerFactory.getLogger(AdminUserController.class);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbcTemplate;

    public AdminUserController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 用户分页列表，keyword 模糊匹配用户名/昵称。 */
    @GetMapping
    public PageResponse<UserResponse> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 100);
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (username LIKE ? OR nickname LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_user" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(safeSize);
        pageArgs.add((safePage - 1) * safeSize);
        List<UserResponse> records = jdbcTemplate.query(
                "SELECT id, username, nickname, role, COALESCE(status, 1) AS status, create_time "
                        + "FROM t_user" + where + " ORDER BY id DESC LIMIT ? OFFSET ?",
                this::mapUser, pageArgs.toArray());
        return new PageResponse<>(total == null ? 0 : total, records);
    }

    /** 禁用（status=0）/启用（status=1）用户。 */
    @PutMapping("/{id}/status")
    public UserResponse updateStatus(@PathVariable Long id,
                                     @Valid @RequestBody StatusRequest body,
                                     HttpServletRequest request) {
        Long operatorId = (Long) request.getAttribute(AuthInterceptor.ATTR_USER_ID);
        List<UserResponse> list = jdbcTemplate.query(
                "SELECT id, username, nickname, role, COALESCE(status, 1) AS status, create_time "
                        + "FROM t_user WHERE id = ?",
                this::mapUser, id);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
        }
        UserResponse target = list.get(0);
        if (body.status() == 0) {
            if (id.equals(operatorId)) {
                throw new IllegalArgumentException("不能禁用自己的账号");
            }
            if ("ADMIN".equals(target.role())) {
                throw new IllegalArgumentException("不能禁用管理员账号");
            }
        }
        jdbcTemplate.update("UPDATE t_user SET status = ? WHERE id = ?", body.status(), id);
        log.info("管理员{}用户 operatorId={} targetUserId={}", body.status() == 0 ? "禁用" : "启用",
                operatorId, id);
        return new UserResponse(target.id(), target.username(), target.nickname(),
                target.role(), body.status(), target.createTime());
    }

    private UserResponse mapUser(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp createTime = rs.getTimestamp("create_time");
        return new UserResponse(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("nickname"),
                rs.getString("role"),
                rs.getInt("status"),
                createTime == null ? null : createTime.toLocalDateTime().format(TIME_FORMAT));
    }

    public record StatusRequest(
            @NotNull(message = "status 不能为空")
            @Min(value = 0, message = "status 只能是 0 或 1")
            @Max(value = 1, message = "status 只能是 0 或 1") Integer status) {
    }

    public record UserResponse(Long id, String username, String nickname, String role,
                               Integer status, String createTime) {
    }

    public record PageResponse<T>(Long total, List<T> records) {
    }
}
