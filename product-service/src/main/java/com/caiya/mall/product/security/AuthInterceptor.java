package com.caiya.mall.product.security;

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
 * 鉴权拦截器：解析 Authorization: Bearer &lt;token&gt;，
 * 无 token 或无效返回 401 {message}；requireAdmin 模式下角色不是 ADMIN 返回 403；
 * mutatingOnly 模式下只校验写请求（POST/PUT/DELETE），GET 放行
 * （用于评价列表游客可看、发表评价需登录）。
 * 校验通过把 userId/username/role 放进 request 属性供 Controller 取用。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_USER_ID = "userId";
    public static final String ATTR_USERNAME = "username";
    public static final String ATTR_ROLE = "role";

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final boolean requireAdmin;
    private final boolean mutatingOnly;

    @Autowired
    public AuthInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this(jwtUtil, objectMapper, true, false);
    }

    public AuthInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper,
                           boolean requireAdmin, boolean mutatingOnly) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
        this.requireAdmin = requireAdmin;
        this.mutatingOnly = mutatingOnly;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (mutatingOnly && "GET".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            writeError(response, HttpStatus.UNAUTHORIZED, "请先登录");
            return false;
        }
        JwtUtil.Claims claims;
        try {
            claims = jwtUtil.parseAndVerify(authorization.substring("Bearer ".length()).trim());
        } catch (IllegalArgumentException e) {
            writeError(response, HttpStatus.UNAUTHORIZED, e.getMessage());
            return false;
        }
        if (requireAdmin && !"ADMIN".equals(claims.role())) {
            writeError(response, HttpStatus.FORBIDDEN, "需要管理员权限");
            return false;
        }
        request.setAttribute(ATTR_USER_ID, claims.userId());
        request.setAttribute(ATTR_USERNAME, claims.username());
        request.setAttribute(ATTR_ROLE, claims.role());
        return true;
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message) throws Exception {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(Map.of("message", message)));
    }
}
