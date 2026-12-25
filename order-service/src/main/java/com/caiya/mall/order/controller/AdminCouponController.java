package com.caiya.mall.order.controller;

import com.caiya.mall.order.security.JwtUtil;
import com.caiya.mall.order.service.CouponService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 后台优惠券管理（需 ADMIN）：券模板 CRUD。
 */
@RestController
@RequestMapping("/api/admin/coupons")
public class AdminCouponController {

    private final CouponService couponService;
    private final JwtUtil jwtUtil;

    public AdminCouponController(CouponService couponService, JwtUtil jwtUtil) {
        this.couponService = couponService;
        this.jwtUtil = jwtUtil;
    }

    @GetMapping
    public List<CouponService.CouponView> list(HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return couponService.listAdmin();
    }

    @PostMapping
    public CouponService.CouponView create(@RequestBody CouponService.CouponRequest request,
                                           HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return couponService.createAdmin(request);
    }

    @PutMapping("/{id}")
    public CouponService.CouponView update(@PathVariable long id,
                                           @RequestBody CouponService.CouponRequest request,
                                           HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        return couponService.updateAdmin(id, request);
    }

    @DeleteMapping("/{id}")
    public Map<String, Boolean> delete(@PathVariable long id, HttpServletRequest httpRequest) {
        jwtUtil.requireAdmin(httpRequest);
        couponService.deleteAdmin(id);
        return Map.of("success", true);
    }
}
