package com.caiya.mall.user.config;

import com.caiya.mall.user.security.AuthInterceptor;
import com.caiya.mall.user.security.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册登录校验拦截器：/api/users/** 需要登录，/api/admin/** 需要 ADMIN，
 * /api/auth/**（注册/登录）放行。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    public WebMvcConfig(AuthInterceptor authInterceptor, JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.authInterceptor = authInterceptor;
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor).addPathPatterns("/api/users/**");
        registry.addInterceptor(new AuthInterceptor(jwtUtil, objectMapper, true))
                .addPathPatterns("/api/admin/**");
    }
}
