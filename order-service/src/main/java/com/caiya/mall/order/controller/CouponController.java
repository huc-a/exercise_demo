package com.caiya.mall.order.controller;

import com.caiya.mall.order.security.JwtUtil;
import com.caiya.mall.order.service.CouponService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 前台优惠券接口（需登录）：可领取列表、领取、我的优惠券。
 */
@RestController
@RequestMapping("/api/coupons")
public class CouponController {

    private final CouponService couponService;
    private final JwtUtil jwtUtil;

    public CouponController(CouponService couponService, JwtUtil jwtUtil) {
        this.couponService = couponService;
        this.jwtUtil = jwtUtil;
    }

    /** 可领取的优惠券列表，claimed 表示当前用户是否已领过。 */
    @GetMapping
    public List<CouponService.CouponView> claimable(HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        return couponService.listClaimable(user.userId());
    }

    /** 领取一张优惠券（库存/重复/过期校验在 service）。 */
    @PostMapping("/{id}/claim")
    public CouponService.UserCouponView claim(@PathVariable long id, HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        return couponService.claim(user.userId(), id);
    }

    /** 我的优惠券，可按 status=UNUSED/USED/EXPIRED 过滤。 */
    @GetMapping("/mine")
    public List<CouponService.UserCouponView> mine(@RequestParam(required = false) String status,
                                                   HttpServletRequest httpRequest) {
        JwtUtil.AuthUser user = jwtUtil.requireUser(httpRequest);
        return couponService.listMine(user.userId(), status);
    }
}
