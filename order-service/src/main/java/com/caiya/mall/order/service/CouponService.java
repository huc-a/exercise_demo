package com.caiya.mall.order.service;

import com.caiya.mall.order.common.ApiException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 优惠券逻辑：领取、我的优惠券、后台 CRUD，以及下单用券的校验与金额计算。
 * 表：t_coupon（券模板）、t_user_coupon（用户领取记录），都在 mall_order_db，
 * 与订单同库，所以用券/退券和建单在同一个本地事务里即可保证一致，
 * 再由 Seata 全局事务覆盖远程扣库存。
 *
 * 约定：t_coupon.status 为整数 1=启用 0=停用（与商品 status 一致）；
 * type=FULL_REDUCTION 时 discount_value 为满减金额，type=DISCOUNT 时为折扣率（如 0.9）。
 */
@Service
public class CouponService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbc;

    public CouponService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ---------- DTO ----------

    /** 券模板视图；claimed 表示当前用户是否已领取（后台列表恒为 false）。 */
    public record CouponView(long id, String name, String type, BigDecimal threshold,
                             BigDecimal discountValue, int totalCount, int claimedCount,
                             String startTime, String endTime, int status, boolean claimed) {
    }

    /** 我的优惠券：领取记录 + 券面信息。status=UNUSED/USED/EXPIRED。 */
    public record UserCouponView(long userCouponId, long couponId, String name, String type,
                                 BigDecimal threshold, BigDecimal discountValue, String status,
                                 String claimTime, String useTime, Long orderId,
                                 String startTime, String endTime) {
    }

    /** 后台新建/修改券模板入参；时间格式 yyyy-MM-dd HH:mm:ss，可为空表示不限。 */
    public record CouponRequest(String name, String type, BigDecimal threshold,
                                BigDecimal discountValue, Integer totalCount,
                                String startTime, String endTime, Integer status) {
    }

    /** 下单用券校验结果：算好的优惠金额。 */
    record CouponUse(long userCouponId, BigDecimal discountAmount) {
    }

    // ---------- 前台 ----------

    /** 可领取列表：启用中、未过期、还有库存的券，带当前用户是否已领标记。 */
    public List<CouponView> listClaimable(long userId) {
        return jdbc.query(
                "SELECT c.*, EXISTS(SELECT 1 FROM t_user_coupon uc WHERE uc.coupon_id = c.id AND uc.user_id = ?) AS claimed "
                        + "FROM t_coupon c WHERE c.status = 1 AND c.claimed_count < c.total_count "
                        + "AND (c.start_time IS NULL OR c.start_time <= NOW()) "
                        + "AND (c.end_time IS NULL OR c.end_time >= NOW()) ORDER BY c.id DESC",
                (rs, i) -> mapCoupon(rs, rs.getBoolean("claimed")), userId);
    }

    /**
     * 领取优惠券：先查重复，再用条件 UPDATE 原子扣减可领库存（防并发超发），
     * 最后插入领取记录；任一步失败整个本地事务回滚，claimed_count 不会白加。
     */
    @Transactional(rollbackFor = Exception.class)
    public UserCouponView claim(long userId, long couponId) {
        List<CouponView> rows = jdbc.query("SELECT * FROM t_coupon WHERE id = ?",
                (rs, i) -> mapCoupon(rs, false), couponId);
        if (rows.isEmpty()) {
            throw ApiException.notFound("优惠券不存在");
        }
        CouponView coupon = rows.get(0);
        if (coupon.status() != 1) {
            throw ApiException.badRequest("优惠券已停用");
        }
        LocalDateTime now = LocalDateTime.now();
        if (coupon.startTime() != null && now.isBefore(parseTime(coupon.startTime()))) {
            throw ApiException.badRequest("优惠券尚未开始领取");
        }
        if (coupon.endTime() != null && now.isAfter(parseTime(coupon.endTime()))) {
            throw ApiException.badRequest("优惠券已过期");
        }
        Long dup = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_user_coupon WHERE user_id = ? AND coupon_id = ?",
                Long.class, userId, couponId);
        if (dup != null && dup > 0) {
            throw ApiException.badRequest("已领取过该优惠券");
        }
        int updated = jdbc.update(
                "UPDATE t_coupon SET claimed_count = claimed_count + 1 "
                        + "WHERE id = ? AND status = 1 AND claimed_count < total_count", couponId);
        if (updated == 0) {
            throw ApiException.badRequest("优惠券已被领完");
        }
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(conn -> {
            PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO t_user_coupon (user_id, coupon_id, status, claim_time) VALUES (?, ?, 'UNUSED', NOW())",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, userId);
            ps.setLong(2, couponId);
            return ps;
        }, keyHolder);
        return getUserCoupon(keyHolder.getKey().longValue());
    }

    /** 我的优惠券，可按 status 过滤；已过期未用的在查询时动态标记为 EXPIRED 展示。 */
    public List<UserCouponView> listMine(long userId, String status) {
        boolean filter = status != null && !status.isBlank();
        String sql = "SELECT uc.id AS uc_id, uc.status AS uc_status, uc.claim_time, uc.use_time, uc.order_id, c.* "
                + "FROM t_user_coupon uc JOIN t_coupon c ON c.id = uc.coupon_id WHERE uc.user_id = ? "
                + (filter ? "AND uc.status = ? " : "")
                + "ORDER BY uc.claim_time DESC, uc.id DESC";
        Object[] args = filter ? new Object[]{userId, status} : new Object[]{userId};
        return jdbc.query(sql, (rs, i) -> mapUserCoupon(rs), args);
    }

    // ---------- 下单用券（供 OrderService 在全局事务内调用） ----------

    /**
     * 校验优惠券归属/状态/有效期/门槛并计算优惠金额，不落库；
     * 真正标记 USED 在订单插入后由 markUsed 条件更新完成。
     */
    CouponUse validateForOrder(long userId, long userCouponId, BigDecimal originalAmount) {
        List<UserCouponView> rows = jdbc.query(
                "SELECT uc.id AS uc_id, uc.status AS uc_status, uc.claim_time, uc.use_time, uc.order_id, c.* "
                        + "FROM t_user_coupon uc JOIN t_coupon c ON c.id = uc.coupon_id "
                        + "WHERE uc.id = ? AND uc.user_id = ?",
                (rs, i) -> mapUserCoupon(rs), userCouponId, userId);
        if (rows.isEmpty()) {
            throw ApiException.badRequest("优惠券不存在或不属于当前用户");
        }
        UserCouponView uc = rows.get(0);
        if (!"UNUSED".equals(uc.status())) {
            throw ApiException.badRequest("优惠券状态为 " + uc.status() + "，不能使用");
        }
        LocalDateTime now = LocalDateTime.now();
        if (uc.startTime() != null && now.isBefore(parseTime(uc.startTime()))) {
            throw ApiException.badRequest("优惠券尚未生效");
        }
        if (uc.endTime() != null && now.isAfter(parseTime(uc.endTime()))) {
            throw ApiException.badRequest("优惠券已过期");
        }
        BigDecimal threshold = uc.threshold() == null ? BigDecimal.ZERO : uc.threshold();
        if (originalAmount.compareTo(threshold) < 0) {
            throw ApiException.badRequest("未达到优惠券使用门槛 " + threshold + " 元");
        }
        BigDecimal discount;
        if ("FULL_REDUCTION".equals(uc.type())) {
            discount = uc.discountValue().min(originalAmount);
        } else if ("DISCOUNT".equals(uc.type())) {
            BigDecimal rate = uc.discountValue();
            if (rate == null || rate.compareTo(BigDecimal.ZERO) <= 0 || rate.compareTo(BigDecimal.ONE) > 0) {
                throw ApiException.badRequest("折扣券配置无效");
            }
            discount = originalAmount.multiply(BigDecimal.ONE.subtract(rate))
                    .setScale(2, java.math.RoundingMode.HALF_UP);
        } else {
            throw ApiException.badRequest("未知优惠券类型: " + uc.type());
        }
        return new CouponUse(userCouponId, discount);
    }

    /** 标记已使用：条件更新防并发重复用同一张券，0 行说明已被用掉，抛错回滚整单。 */
    void markUsed(long userCouponId, long orderId) {
        int updated = jdbc.update(
                "UPDATE t_user_coupon SET status = 'USED', use_time = NOW(), order_id = ? "
                        + "WHERE id = ? AND status = 'UNUSED'", orderId, userCouponId);
        if (updated == 0) {
            throw ApiException.badRequest("优惠券已被使用");
        }
    }

    /** 退回优惠券（取消订单/退款成功）：USED -> UNUSED，清空使用痕迹。 */
    void returnCoupon(Long userCouponId) {
        if (userCouponId == null) {
            return;
        }
        jdbc.update("UPDATE t_user_coupon SET status = 'UNUSED', use_time = NULL, order_id = NULL "
                + "WHERE id = ? AND status = 'USED'", userCouponId);
    }

    // ---------- 后台 CRUD ----------

    public List<CouponView> listAdmin() {
        return jdbc.query("SELECT * FROM t_coupon ORDER BY id DESC",
                (rs, i) -> mapCoupon(rs, false));
    }

    @Transactional(rollbackFor = Exception.class)
    public CouponView createAdmin(CouponRequest req) {
        validateRequest(req);
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(conn -> {
            PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO t_coupon (name, type, threshold, discount_value, total_count, claimed_count, start_time, end_time, status) "
                            + "VALUES (?, ?, ?, ?, ?, 0, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            bindCoupon(ps, req);
            return ps;
        }, keyHolder);
        return getCoupon(keyHolder.getKey().longValue());
    }

    @Transactional(rollbackFor = Exception.class)
    public CouponView updateAdmin(long id, CouponRequest req) {
        validateRequest(req);
        getCoupon(id);
        jdbc.update(conn -> {
            PreparedStatement ps = conn.prepareStatement(
                    "UPDATE t_coupon SET name = ?, type = ?, threshold = ?, discount_value = ?, "
                            + "total_count = ?, start_time = ?, end_time = ?, status = ? WHERE id = ?");
            bindCoupon(ps, req);
            ps.setLong(9, id);
            return ps;
        });
        return getCoupon(id);
    }

    /** 删除券模板：已有人领取的不能删（会让领取记录悬空），应改为停用 status=0。 */
    @Transactional(rollbackFor = Exception.class)
    public void deleteAdmin(long id) {
        getCoupon(id);
        Long claimed = jdbc.queryForObject(
                "SELECT COUNT(*) FROM t_user_coupon WHERE coupon_id = ?", Long.class, id);
        if (claimed != null && claimed > 0) {
            throw ApiException.badRequest("该优惠券已被领取，不能删除，请改为停用");
        }
        jdbc.update("DELETE FROM t_coupon WHERE id = ?", id);
    }

    // ---------- 工具 ----------

    private void validateRequest(CouponRequest req) {
        if (req.name() == null || req.name().isBlank()) {
            throw ApiException.badRequest("name 不能为空");
        }
        if (!"FULL_REDUCTION".equals(req.type()) && !"DISCOUNT".equals(req.type())) {
            throw ApiException.badRequest("type 只能是 FULL_REDUCTION 或 DISCOUNT");
        }
        if (req.discountValue() == null || req.discountValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.badRequest("discountValue 必须大于 0");
        }
        if ("DISCOUNT".equals(req.type()) && req.discountValue().compareTo(BigDecimal.ONE) > 0) {
            throw ApiException.badRequest("折扣券 discountValue 为折扣率，不能大于 1");
        }
        if (req.totalCount() == null || req.totalCount() < 0) {
            throw ApiException.badRequest("totalCount 不能为负数");
        }
        // 校验时间格式，解析失败直接 400
        if (req.startTime() != null && !req.startTime().isBlank()) {
            parseTime(req.startTime());
        }
        if (req.endTime() != null && !req.endTime().isBlank()) {
            parseTime(req.endTime());
        }
    }

    private void bindCoupon(PreparedStatement ps, CouponRequest req) throws java.sql.SQLException {
        ps.setString(1, req.name());
        ps.setString(2, req.type());
        ps.setBigDecimal(3, req.threshold() == null ? BigDecimal.ZERO : req.threshold());
        ps.setBigDecimal(4, req.discountValue());
        ps.setInt(5, req.totalCount());
        ps.setTimestamp(6, toTimestamp(req.startTime()));
        ps.setTimestamp(7, toTimestamp(req.endTime()));
        ps.setInt(8, req.status() == null ? 1 : req.status());
    }

    private CouponView getCoupon(long id) {
        List<CouponView> rows = jdbc.query("SELECT * FROM t_coupon WHERE id = ?",
                (rs, i) -> mapCoupon(rs, false), id);
        if (rows.isEmpty()) {
            throw ApiException.notFound("优惠券不存在");
        }
        return rows.get(0);
    }

    private UserCouponView getUserCoupon(long userCouponId) {
        List<UserCouponView> rows = jdbc.query(
                "SELECT uc.id AS uc_id, uc.status AS uc_status, uc.claim_time, uc.use_time, uc.order_id, c.* "
                        + "FROM t_user_coupon uc JOIN t_coupon c ON c.id = uc.coupon_id WHERE uc.id = ?",
                (rs, i) -> mapUserCoupon(rs), userCouponId);
        if (rows.isEmpty()) {
            throw ApiException.notFound("优惠券记录不存在");
        }
        return rows.get(0);
    }

    private CouponView mapCoupon(java.sql.ResultSet rs, boolean claimed) throws java.sql.SQLException {
        return new CouponView(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("type"),
                rs.getBigDecimal("threshold"),
                rs.getBigDecimal("discount_value"),
                rs.getInt("total_count"),
                rs.getInt("claimed_count"),
                formatTime(rs.getTimestamp("start_time")),
                formatTime(rs.getTimestamp("end_time")),
                rs.getInt("status"),
                claimed);
    }

    private UserCouponView mapUserCoupon(java.sql.ResultSet rs) throws java.sql.SQLException {
        String status = rs.getString("uc_status");
        String endTime = formatTime(rs.getTimestamp("end_time"));
        // 未使用且已过有效期的，展示为 EXPIRED（不回写库，避免定时任务；用券校验也会拦截）
        if ("UNUSED".equals(status) && endTime != null
                && LocalDateTime.now().isAfter(parseTime(endTime))) {
            status = "EXPIRED";
        }
        long orderId = rs.getLong("order_id");
        boolean orderIdNull = rs.wasNull();
        return new UserCouponView(
                rs.getLong("uc_id"),
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("type"),
                rs.getBigDecimal("threshold"),
                rs.getBigDecimal("discount_value"),
                status,
                formatTime(rs.getTimestamp("claim_time")),
                formatTime(rs.getTimestamp("use_time")),
                orderIdNull ? null : orderId,
                formatTime(rs.getTimestamp("start_time")),
                endTime);
    }

    private LocalDateTime parseTime(String text) {
        try {
            return LocalDateTime.parse(text.trim().replace('T', ' '), TIME_FMT);
        } catch (Exception e) {
            throw ApiException.badRequest("时间格式应为 yyyy-MM-dd HH:mm:ss: " + text);
        }
    }

    private Timestamp toTimestamp(String text) {
        return (text == null || text.isBlank()) ? null : Timestamp.valueOf(parseTime(text));
    }

    private String formatTime(Timestamp ts) {
        return ts == null ? null : ts.toLocalDateTime().format(TIME_FMT);
    }
}
