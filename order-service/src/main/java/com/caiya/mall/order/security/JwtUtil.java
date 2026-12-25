package com.caiya.mall.order.security;

import com.caiya.mall.order.common.ApiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

/**
 * 手写 JWT HS256 校验（不引第三方 JWT 库）。
 * 约定：user-service 签发，claims 含 sub=userId、username、role（USER/ADMIN），
 * 请求头 Authorization: Bearer &lt;token&gt;。密钥来自环境变量 JWT_SECRET，各服务必须一致。
 */
@Component
public class JwtUtil {

    private final byte[] secret;
    private final ObjectMapper objectMapper;

    public JwtUtil(@Value("${jwt.secret}") String secret, ObjectMapper objectMapper) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.objectMapper = objectMapper;
    }

    /** 登录用户信息（从 JWT claims 解析）。 */
    public record AuthUser(long userId, String username, String role) {
        public boolean isAdmin() {
            return "ADMIN".equals(role);
        }
    }

    /** 校验并解析 Bearer token，未登录/过期/签名错误抛 401。 */
    public AuthUser requireUser(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw ApiException.unauthorized("未登录");
        }
        return parse(header.substring("Bearer ".length()).trim());
    }

    /** 校验登录且角色为 ADMIN，否则 401/403。 */
    public AuthUser requireAdmin(HttpServletRequest request) {
        AuthUser user = requireUser(request);
        if (!user.isAdmin()) {
            throw ApiException.forbidden("需要管理员权限");
        }
        return user;
    }

    private AuthUser parse(String token) {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw ApiException.unauthorized("登录凭证无效");
        }
        try {
            JsonNode header = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[0]));
            if (!"HS256".equals(header.path("alg").asText())) {
                throw ApiException.unauthorized("登录凭证无效");
            }
            // 验签：HmacSHA256(header.payload, secret) 与第三段比对（常量时间比较防时序攻击）
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] expected = mac.doFinal((parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8));
            byte[] actual = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expected, actual)) {
                throw ApiException.unauthorized("登录凭证无效");
            }
            JsonNode payload = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
            long exp = payload.path("exp").asLong(0);
            if (exp > 0 && exp < System.currentTimeMillis() / 1000) {
                throw ApiException.unauthorized("登录已过期，请重新登录");
            }
            // sub 可能是数字也可能是字符串，两种都兼容
            JsonNode sub = payload.path("sub");
            long userId = sub.isNumber() ? sub.asLong() : Long.parseLong(sub.asText());
            String username = payload.path("username").asText("");
            String role = payload.path("role").asText("USER");
            return new AuthUser(userId, username, role);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.unauthorized("登录凭证无效");
        }
    }
}
