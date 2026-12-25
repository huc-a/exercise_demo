package com.caiya.mall.product.config;

import com.caiya.mall.product.security.AuthInterceptor;
import com.caiya.mall.product.security.InternalTokenInterceptor;
import com.caiya.mall.product.security.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册拦截器：
 * /api/admin/** 走 JWT + ADMIN 角色校验；/internal/** 走内部令牌校验；
 * /api/favorites/** 收藏需登录；评价列表 GET 放行、发表评价 POST 需登录；
 * 前台 /api/products、/api/categories 不拦截，游客可浏览。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final InternalTokenInterceptor internalTokenInterceptor;
    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    public WebMvcConfig(AuthInterceptor authInterceptor,
                        InternalTokenInterceptor internalTokenInterceptor,
                        JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.authInterceptor = authInterceptor;
        this.internalTokenInterceptor = internalTokenInterceptor;
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor).addPathPatterns("/api/admin/**");
        registry.addInterceptor(new AuthInterceptor(jwtUtil, objectMapper, false, false))
                .addPathPatterns("/api/favorites/**");
        registry.addInterceptor(new AuthInterceptor(jwtUtil, objectMapper, false, true))
                .addPathPatterns("/api/products/*/reviews");
        registry.addInterceptor(internalTokenInterceptor).addPathPatterns("/internal/**");
    }
}
