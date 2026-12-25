package com.caiya.mall.order.controller;

import com.caiya.mall.order.security.JwtUtil;
import com.caiya.mall.order.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商城后台订单接口（需 ADMIN 角色）。
 */
@RestController
public class AdminOrderController {

    private final OrderService orderService;
    private final JwtUtil jwtUtil;

    public AdminOrderController(OrderService orderService, JwtUtil jwtUtil) {
        this.orderService = orderService;
        this.jwtUtil = jwtUtil;
    }

    /** 全部订单分页列表，可按 status 过滤（UNPAID/PAID/SHIPPED/CANCELLED）。 */
    @GetMapping("/api/admin/orders")
    public OrderService.PageView list(@RequestParam(required = false) String status,
                                      @RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "10") int size,
                                      HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return orderService.listAdminOrders(status, page, size);
    }

    /** 发货：PAID -> SHIPPED。 */
    @PostMapping("/api/admin/orders/{id}/ship")
    public OrderService.OrderView ship(@PathVariable long id, HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return orderService.ship(id);
    }

    /** 同意退款：REFUNDING -> REFUNDED，恢复库存并退回优惠券。 */
    @PostMapping("/api/admin/orders/{id}/refund-approve")
    public OrderService.OrderView refundApprove(@PathVariable long id, HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return orderService.approveRefund(id);
    }

    /** 拒绝退款：REFUNDING -> 退款前状态（PAID/SHIPPED）。 */
    @PostMapping("/api/admin/orders/{id}/refund-reject")
    public OrderService.OrderView refundReject(@PathVariable long id, HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return orderService.rejectRefund(id);
    }

    /** 近7天订单趋势（日期/订单数/实付金额，含0补齐）。 */
    @GetMapping("/api/admin/stats/trend")
    public java.util.List<OrderService.TrendView> statsTrend(HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return orderService.statsTrend();
    }

    /** 按分类销售额（金额/订单数，降序）。 */
    @GetMapping("/api/admin/stats/categories")
    public java.util.List<OrderService.CategorySalesView> statsCategories(HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return orderService.statsCategories();
    }

    /** 后台首页统计：订单总数、已支付订单数、已支付总金额（PAID+SHIPPED）。 */
    @GetMapping("/api/admin/stats")
    public OrderService.StatsView stats(HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return orderService.stats();
    }
}
