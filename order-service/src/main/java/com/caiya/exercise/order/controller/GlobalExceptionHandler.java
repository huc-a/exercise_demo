package com.caiya.exercise.order.controller;

import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * 统一异常处理：业务异常和下游调用失败都返回 400 + {"message": "..."}。
 * 注意：异常先在 service 层触发 Seata 回滚，再到这里被转成 HTTP 响应，顺序没问题。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler({IllegalStateException.class, IllegalArgumentException.class})
    public ResponseEntity<Map<String, String>> handleBusiness(RuntimeException e) {
        return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
    }

    /** 下游服务返回 4xx/5xx 时 Feign 抛这个异常，把下游的 message 透传出来。 */
    @ExceptionHandler(FeignException.class)
    public ResponseEntity<Map<String, String>> handleFeign(FeignException e) {
        log.warn("下游服务调用失败 status={} body={}", e.status(), e.contentUTF8());
        return ResponseEntity.badRequest().body(Map.of("message", extractMessage(e)));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .orElse("请求参数不合法");
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatus(ResponseStatusException e) {
        HttpStatus status = HttpStatus.valueOf(e.getStatusCode().value());
        String message = e.getReason() != null ? e.getReason() : status.getReasonPhrase();
        return ResponseEntity.status(status).body(Map.of("message", message));
    }

    /** 从下游返回的 {"message":"库存不足..."} 里抠出 message，抠不到就用通用提示。 */
    private String extractMessage(FeignException e) {
        String body = e.contentUTF8();
        if (body != null) {
            int start = body.indexOf("\"message\"");
            if (start >= 0) {
                int colon = body.indexOf(':', start);
                int firstQuote = body.indexOf('"', colon + 1);
                int lastQuote = body.indexOf('"', firstQuote + 1);
                if (colon >= 0 && firstQuote >= 0 && lastQuote > firstQuote) {
                    return body.substring(firstQuote + 1, lastQuote);
                }
            }
        }
        return "下游服务调用失败，状态码 " + e.status();
    }
}
