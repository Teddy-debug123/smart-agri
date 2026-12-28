package com.agri.common.util;

import cn.hutool.jwt.JWT;

import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * 极简 JWT 工具，密钥长度 35 字节，满足 HS256 要求
 */
public class JwtUtil {

    private static final byte[] KEY = "smart-agri-jwt-secret-key-2026-0712".getBytes(StandardCharsets.UTF_8);
    private static final long EXPIRE = 7L * 24 * 3600 * 1000;

    public static String create(Long userId, String username) {
        return JWT.create()
                .setPayload("userId", userId)
                .setPayload("username", username)
                .setExpiresAt(new Date(System.currentTimeMillis() + EXPIRE))
                .setKey(KEY)
                .sign();
    }

    public static Long parseUserId(String token) {
        try {
            JWT jwt = JWT.of(token).setKey(KEY);
            if (!jwt.verify()) {
                return null;
            }
            Object v = jwt.getPayload("userId");
            return v == null ? null : Long.valueOf(String.valueOf(v));
        } catch (Exception e) {
            return null;
        }
    }

    public static String parseUsername(String token) {
        try {
            JWT jwt = JWT.of(token).setKey(KEY);
            if (!jwt.verify()) {
                return null;
            }
            Object v = jwt.getPayload("username");
            return v == null ? null : String.valueOf(v);
        } catch (Exception e) {
            return null;
        }
    }
}
