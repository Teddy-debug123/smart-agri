package com.agri.gateway.filter;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTValidator;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 网关统一身份解析：
 * - 校验 JWT（签名 + 有效期），把 userId / role / username 注入内部请求头
 * - 抹掉客户端自带的 X-User-*，防伪造
 * - 游客只读：胁迫诊断、环境推演等写接口在网关直接拦截
 */
@Component
public class JwtAuthGatewayFilter implements GlobalFilter, Ordered {

    private static final byte[] KEY = "smart-agri-jwt-secret-key-2026-0712".getBytes(StandardCharsets.UTF_8);

    private static final String[] WRITE_GUARD_PREFIX = {
            "/api/v1/stress", "/api/v1/forecast"
    };

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return chain.filter(exchange);
        }
        String path = request.getURI().getPath();
        Map<String, Object> claims = parse(token(request));

        // 只读接口对游客开放；写接口未登录直接 401，避免无效令牌阻塞浏览
        if (requiresLogin(request.getMethod(), path) && claims == null) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, 40100, "游客仅可查看数据，请先登录后操作");
        }

        ServerHttpRequest.Builder builder = request.mutate()
                .headers(headers -> {
                    headers.remove("X-User-Id");
                    headers.remove("X-User-Role");
                    headers.remove("X-Username");
                });
        if (claims != null) {
            builder.header("X-User-Id", String.valueOf(claims.get("userId")))
                    .header("X-User-Role", String.valueOf(claims.get("role")))
                    .header("X-Username", String.valueOf(claims.get("username")))
                    .header("X-Token-Jti", String.valueOf(claims.get("jti")));
        }
        return chain.filter(exchange.mutate().request(builder.build()).build());
    }

    private boolean requiresLogin(HttpMethod method, String path) {
        if (method == null || HttpMethod.GET.equals(method)) {
            return false;
        }
        for (String prefix : WRITE_GUARD_PREFIX) {
            if (path.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private String token(ServerHttpRequest request) {
        String auth = request.getHeaders().getFirst("Authorization");
        return auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null;
    }

    private Map<String, Object> parse(String token) {
        if (token == null || token.isEmpty()) {
            return null;
        }
        try {
            JWT jwt = JWT.of(token).setKey(KEY);
            if (!jwt.verify()) {
                return null;
            }
            JWTValidator.of(jwt).validateDate();
            Object uid = jwt.getPayload("userId");
            if (uid == null) {
                return null;
            }
            String typ = jwt.getPayload("typ") == null ? "access" : String.valueOf(jwt.getPayload("typ"));
            if (!"access".equals(typ)) {
                return null;
            }
            return Map.of(
                    "userId", Long.valueOf(String.valueOf(uid)),
                    "role", jwt.getPayload("role") == null ? 1 : Integer.valueOf(String.valueOf(jwt.getPayload("role"))),
                    "username", String.valueOf(jwt.getPayload("username")),
                    "jti", String.valueOf(jwt.getPayload("jti"))
            );
        } catch (Exception e) {
            return null;
        }
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, int code, String msg) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"code\":" + code + ",\"msg\":\"" + msg + "\",\"data\":null}";
        DataBuffer buffer = exchange.getResponse().bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
