package com.caiya.mall.user.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 登录校验拦截器：解析 Authorization: Bearer &lt;token&gt;，
 * 校验通过把 userId/username/role 放进 request 属性供 Controller 取用；
 * 无 token 或无效返回 401 {message}。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_USER_ID = "userId";
    public static final String ATTR_USERNAME = "username";
    public static final String ATTR_ROLE = "role";

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    /** true 时额外要求 ADMIN 角色（挂在 /api/admin/** 上）。 */
    private final boolean requireAdmin;

    @Autowired
    public AuthInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this(jwtUtil, objectMapper, false);
    }

    public AuthInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper, boolean requireAdmin) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
        this.requireAdmin = requireAdmin;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            writeError(response, HttpStatus.UNAUTHORIZED, "请先登录");
            return false;
        }
        try {
            JwtUtil.Claims claims = jwtUtil.parseAndVerify(authorization.substring("Bearer ".length()).trim());
            if (requireAdmin && !"ADMIN".equals(claims.role())) {
                writeError(response, HttpStatus.FORBIDDEN, "需要管理员权限");
                return false;
            }
            request.setAttribute(ATTR_USER_ID, claims.userId());
            request.setAttribute(ATTR_USERNAME, claims.username());
            request.setAttribute(ATTR_ROLE, claims.role());
            return true;
        } catch (IllegalArgumentException e) {
            writeError(response, HttpStatus.UNAUTHORIZED, e.getMessage());
            return false;
        }
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message) throws Exception {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(Map.of("message", message)));
    }
}
