package com.caiya.mall.product.security;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 手写 HS256 JWT，不引 jjwt：header.payload.signature 三段 Base64Url 拼接，
 * 签名 = HMAC-SHA256(header + "." + payload, secret)。
 * claims：sub=userId（字符串）、username、role、iat、exp（7 天过期）。
 * 商品服务不签发 token，只验用户服务签发的；所有服务共用同一 JWT_SECRET。
 */
@Component
public class JwtUtil {

    private static final Duration TOKEN_TTL = Duration.ofDays(7);

    private final String secret;
    private final ObjectMapper objectMapper;

    public JwtUtil(@Value("${jwt.secret}") String secret, ObjectMapper objectMapper) {
        this.secret = secret;
        this.objectMapper = objectMapper;
    }

    public String createToken(Long userId, String username, String role) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", String.valueOf(userId));
        payload.put("username", username);
        payload.put("role", role);
        payload.put("iat", now);
        payload.put("exp", now + TOKEN_TTL.getSeconds());
        try {
            String encodedHeader = base64Url(objectMapper.writeValueAsBytes(header));
            String encodedPayload = base64Url(objectMapper.writeValueAsBytes(payload));
            String signingInput = encodedHeader + "." + encodedPayload;
            return signingInput + "." + base64Url(hmac(signingInput));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("生成 token 失败", e);
        }
    }

    /**
     * 校验签名与过期时间，成功返回 claims；任何一步失败抛 IllegalArgumentException，
     * 由拦截器统一转成 401。
     */
    public Claims parseAndVerify(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("缺少 token");
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new IllegalArgumentException("token 格式不正确");
        }
        // 常量时间比较签名，避免时序攻击逐字节试探
        byte[] expected = hmac(parts[0] + "." + parts[1]);
        byte[] actual;
        try {
            actual = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("token 签名不正确");
        }
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new IllegalArgumentException("token 签名不正确");
        }
        try {
            JsonNode payload = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
            long exp = payload.path("exp").asLong(0);
            if (exp <= Instant.now().getEpochSecond()) {
                throw new IllegalArgumentException("token 已过期，请重新登录");
            }
            Long userId = Long.valueOf(payload.path("sub").asText());
            String username = payload.path("username").asText(null);
            String role = payload.path("role").asText(null);
            if (username == null || role == null) {
                throw new IllegalArgumentException("token 内容不完整");
            }
            return new Claims(userId, username, role);
        } catch (IllegalArgumentException e) {
            // 含 NumberFormatException（sub 不是数字）与上面主动抛的校验失败
            throw e.getMessage() != null && e.getMessage().startsWith("token")
                    ? e : new IllegalArgumentException("token 内容不正确");
        } catch (Exception e) {
            throw new IllegalArgumentException("token 解析失败");
        }
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("token 签名失败", e);
        }
    }

    private String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record Claims(Long userId, String username, String role) {
    }
}
