package com.caiya.mall.product.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;

/**
 * 内部接口校验（只挂 /internal/**）：这些接口不走网关，只供订单服务在
 * Docker 内网直连调用扣库存/查价。请求头 X-Internal-Token 必须等于
 * 环境变量 INTERNAL_TOKEN，否则 403，防止外部绕过网关直接扣库存。
 */
@Component
public class InternalTokenInterceptor implements HandlerInterceptor {

    private final String internalToken;
    private final ObjectMapper objectMapper;

    public InternalTokenInterceptor(@Value("${internal.token}") String internalToken,
                                    ObjectMapper objectMapper) {
        this.internalToken = internalToken;
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String token = request.getHeader("X-Internal-Token");
        boolean ok = token != null && MessageDigest.isEqual(
                token.getBytes(StandardCharsets.UTF_8),
                internalToken.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write(objectMapper.writeValueAsString(
                    Map.of("message", "内部接口令牌不正确")));
            return false;
        }
        return true;
    }
}
