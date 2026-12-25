package com.caiya.mall.user.controller;

import com.caiya.mall.user.security.AuthInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 收货地址簿（/api/users/addresses，登录后可用）。
 * 所有操作都带 user_id 条件，只能操作自己的地址；越权访问按不存在处理（404）。
 * 默认地址同一用户最多一个：设默认/新增默认时先清掉其他默认，事务保证原子性。
 */
@RestController
@RequestMapping("/api/users/addresses")
public class AddressController {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String COLUMNS =
            "id, user_id, receiver_name, receiver_phone, province, city, district, detail, "
                    + "is_default, create_time";

    private final JdbcTemplate jdbcTemplate;

    public AddressController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** 地址列表：默认地址排最前，其余按创建时间倒序。 */
    @GetMapping
    public List<AddressResponse> list(HttpServletRequest request) {
        Long userId = currentUserId(request);
        return jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM t_address WHERE user_id = ? "
                        + "ORDER BY is_default DESC, create_time DESC, id DESC",
                this::mapAddress, userId);
    }

    @PostMapping
    @Transactional(rollbackFor = Exception.class)
    public AddressResponse create(@Valid @RequestBody AddressRequest body, HttpServletRequest request) {
        Long userId = currentUserId(request);
        boolean makeDefault = Boolean.TRUE.equals(body.isDefault());
        if (makeDefault) {
            clearDefault(userId);
        }
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO t_address (user_id, receiver_name, receiver_phone, province, city, "
                            + "district, detail, is_default) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setString(2, body.receiverName().trim());
            ps.setString(3, body.receiverPhone().trim());
            ps.setString(4, trimOrNull(body.province()));
            ps.setString(5, trimOrNull(body.city()));
            ps.setString(6, trimOrNull(body.district()));
            ps.setString(7, body.detail().trim());
            ps.setInt(8, makeDefault ? 1 : 0);
            return ps;
        }, keyHolder);
        return findOwnAddress(userId, keyHolder.getKey().longValue());
    }

    @PutMapping("/{id}")
    @Transactional(rollbackFor = Exception.class)
    public AddressResponse update(@PathVariable Long id,
                                  @Valid @RequestBody AddressRequest body,
                                  HttpServletRequest request) {
        Long userId = currentUserId(request);
        AddressResponse existing = findOwnAddress(userId, id);
        boolean makeDefault = body.isDefault() == null ? existing.isDefault() : body.isDefault();
        if (makeDefault) {
            clearDefault(userId);
        }
        jdbcTemplate.update(
                "UPDATE t_address SET receiver_name = ?, receiver_phone = ?, province = ?, city = ?, "
                        + "district = ?, detail = ?, is_default = ? WHERE id = ? AND user_id = ?",
                body.receiverName().trim(), body.receiverPhone().trim(),
                trimOrNull(body.province()), trimOrNull(body.city()), trimOrNull(body.district()),
                body.detail().trim(), makeDefault ? 1 : 0, id, userId);
        return findOwnAddress(userId, id);
    }

    @DeleteMapping("/{id}")
    public Map<String, Boolean> delete(@PathVariable Long id, HttpServletRequest request) {
        Long userId = currentUserId(request);
        int rows = jdbcTemplate.update(
                "DELETE FROM t_address WHERE id = ? AND user_id = ?", id, userId);
        if (rows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "地址不存在");
        }
        return Map.of("success", true);
    }

    /** 设为默认地址：先清该用户全部默认，再把这一条置 1。 */
    @PostMapping("/{id}/default")
    @Transactional(rollbackFor = Exception.class)
    public AddressResponse setDefault(@PathVariable Long id, HttpServletRequest request) {
        Long userId = currentUserId(request);
        findOwnAddress(userId, id);
        clearDefault(userId);
        jdbcTemplate.update(
                "UPDATE t_address SET is_default = 1 WHERE id = ? AND user_id = ?", id, userId);
        return findOwnAddress(userId, id);
    }

    private void clearDefault(Long userId) {
        jdbcTemplate.update("UPDATE t_address SET is_default = 0 WHERE user_id = ?", userId);
    }

    private AddressResponse findOwnAddress(Long userId, Long id) {
        List<AddressResponse> list = jdbcTemplate.query(
                "SELECT " + COLUMNS + " FROM t_address WHERE id = ? AND user_id = ?",
                this::mapAddress, id, userId);
        if (list.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "地址不存在");
        }
        return list.get(0);
    }

    private Long currentUserId(HttpServletRequest request) {
        return (Long) request.getAttribute(AuthInterceptor.ATTR_USER_ID);
    }

    private String trimOrNull(String value) {
        // 省/市/区县列 NOT NULL，未传时存空字符串避免插入失败
        return value == null ? "" : value.trim();
    }

    private AddressResponse mapAddress(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        Timestamp createTime = rs.getTimestamp("create_time");
        return new AddressResponse(
                rs.getLong("id"),
                rs.getLong("user_id"),
                rs.getString("receiver_name"),
                rs.getString("receiver_phone"),
                rs.getString("province"),
                rs.getString("city"),
                rs.getString("district"),
                rs.getString("detail"),
                rs.getInt("is_default") == 1,
                createTime == null ? null : createTime.toLocalDateTime().format(TIME_FORMAT));
    }

    public record AddressRequest(
            @NotBlank(message = "收货人不能为空")
            @Size(max = 32, message = "收货人最长32个字符") String receiverName,
            @NotBlank(message = "手机号不能为空")
            @Pattern(regexp = "^[0-9+\\- ]{6,20}$", message = "手机号格式不正确") String receiverPhone,
            @Size(max = 32, message = "省份最长32个字符") String province,
            @Size(max = 32, message = "城市最长32个字符") String city,
            @Size(max = 32, message = "区县最长32个字符") String district,
            @NotBlank(message = "详细地址不能为空")
            @Size(max = 255, message = "详细地址最长255个字符") String detail,
            Boolean isDefault) {
    }

    public record AddressResponse(Long id, Long userId, String receiverName, String receiverPhone,
                                  String province, String city, String district, String detail,
                                  Boolean isDefault, String createTime) {
    }
}
