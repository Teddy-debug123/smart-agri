package com.agri.common.util;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTValidator;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * 极简 JWT 工具，密钥长度 35 字节，满足 HS256 要求
 * - access token：携带 userId / username / role / jti / typ=access
 * - refresh token：仅携带 userId / jti / typ=refresh，由 agri-user 会话表校验
 */
public class JwtUtil {

    private static final byte[] KEY = "smart-agri-jwt-secret-key-2026-0712".getBytes(StandardCharsets.UTF_8);
    private static final long EXPIRE = 7L * 24 * 3600 * 1000;

    public static final String TYPE_ACCESS = "access";
    public static final String TYPE_REFRESH = "refresh";

    public static String create(Long userId, String username) {
        return create(userId, username, 1, null, TYPE_ACCESS, EXPIRE);
    }

    public static String create(Long userId, String username, Integer role, String jti, String type, long ttlMillis) {
        long now = System.currentTimeMillis();
        JWT jwt = JWT.create()
                .setPayload("userId", userId)
                .setPayload("username", username)
                .setPayload("role", role == null ? 1 : role)
                .setPayload("jti", jti)
                .setPayload("typ", type)
                .setIssuedAt(new Date(now))
                .setExpiresAt(new Date(now + ttlMillis));
        return jwt.setKey(KEY).sign();
    }

    /**
     * 校验签名与有效期，返回载荷；失败返回 null
     */
    public static Map<String, Object> verify(String token) {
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
            Map<String, Object> claims = new HashMap<>();
            claims.put("userId", Long.valueOf(String.valueOf(uid)));
            claims.put("username", jwt.getPayload("username") == null ? null : String.valueOf(jwt.getPayload("username")));
            Object role = jwt.getPayload("role");
            claims.put("role", role == null ? 1 : Integer.valueOf(String.valueOf(role)));
            Object jti = jwt.getPayload("jti");
            claims.put("jti", jti == null ? null : String.valueOf(jti));
            Object typ = jwt.getPayload("typ");
            claims.put("typ", typ == null ? TYPE_ACCESS : String.valueOf(typ));
            Object exp = jwt.getPayload("exp");
            claims.put("exp", exp == null ? null : Long.valueOf(String.valueOf(exp)) * 1000);
            return claims;
        } catch (Exception e) {
            return null;
        }
    }

    public static Long parseUserId(String token) {
        Map<String, Object> claims = verify(token);
        return claims == null ? null : (Long) claims.get("userId");
    }

    public static String parseUsername(String token) {
        Map<String, Object> claims = verify(token);
        return claims == null ? null : (String) claims.get("username");
    }
}
