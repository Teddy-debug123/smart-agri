package com.agri.user.service;

import com.agri.common.exception.BizException;
import com.agri.common.util.JwtUtil;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import com.agri.user.config.UserSecurityProperties;
import com.agri.user.entity.User;
import com.agri.user.entity.UserSession;
import com.agri.user.mapper.UserMapper;
import com.agri.user.mapper.UserSessionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * JWT 令牌签发、刷新与撤销（刷新令牌落库，支持轮换与单点退出）
 */
@Service
public class TokenService {

    private final UserSecurityProperties properties;
    private final UserSessionMapper sessionMapper;
    private final UserMapper userMapper;

    public TokenService(UserSecurityProperties properties, UserSessionMapper sessionMapper, UserMapper userMapper) {
        this.properties = properties;
        this.sessionMapper = sessionMapper;
        this.userMapper = userMapper;
    }

    public Map<String, Object> issue(User user) {
        long accessTtl = Math.max(5, properties.getJwt().getAccessMinutes()) * 60_000L;
        long refreshTtl = Math.max(1, properties.getJwt().getRefreshDays()) * 24 * 3600_000L;
        String accessJti = UUID.randomUUID().toString().replace("-", "");
        String refreshJti = UUID.randomUUID().toString().replace("-", "");

        String access = JwtUtil.create(user.getId(), user.getUsername(), user.getRole(), accessJti,
                JwtUtil.TYPE_ACCESS, accessTtl);
        String refresh = JwtUtil.create(user.getId(), user.getUsername(), user.getRole(), refreshJti,
                JwtUtil.TYPE_REFRESH, refreshTtl);

        UserSession session = new UserSession();
        session.setUserId(user.getId());
        session.setAccessJti(accessJti);
        session.setRefreshJti(refreshJti);
        session.setExpiresAt(LocalDateTime.now().plusDays(Math.max(1, properties.getJwt().getRefreshDays())));
        session.setRevoked(0);
        session.setCreateTime(LocalDateTime.now());
        session.setUpdateTime(LocalDateTime.now());
        sessionMapper.insert(session);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", access);
        result.put("refreshToken", refresh);
        result.put("tokenType", "Bearer");
        result.put("expiresIn", accessTtl / 1000);
        return result;
    }

    /**
     * 刷新令牌轮换：旧会话立即作废，签发新的访问 / 刷新令牌
     */
    public Map<String, Object> refresh(String refreshToken) {
        Map<String, Object> claims = JwtUtil.verify(refreshToken);
        if (claims == null || !JwtUtil.TYPE_REFRESH.equals(claims.get("typ"))) {
            throw new ApiException(ErrorCode.INVALID_TOKEN, "刷新令牌无效");
        }
        String jti = String.valueOf(claims.get("jti"));
        UserSession session = sessionMapper.selectOne(new LambdaQueryWrapper<UserSession>()
                .eq(UserSession::getRefreshJti, jti)
                .eq(UserSession::getRevoked, 0)
                .last("limit 1"));
        if (session == null) {
            throw new ApiException(ErrorCode.TOKEN_EXPIRED, "会话已失效，请重新登录");
        }
        if (session.getExpiresAt() != null && session.getExpiresAt().isBefore(LocalDateTime.now())) {
            revokeSession(session.getId());
            throw new ApiException(ErrorCode.TOKEN_EXPIRED, "登录已过期，请重新登录");
        }
        User user = userMapper.selectById(session.getUserId());
        if (user == null || (user.getStatus() != null && user.getStatus() == 0)) {
            revokeSession(session.getId());
            throw new ApiException(ErrorCode.UNAUTHORIZED, "账号不可用");
        }
        revokeSession(session.getId());
        return issue(user);
    }

    /** 退出登录：撤销该访问令牌所属会话（刷新令牌同步失效） */
    public void revoke(Long userId, String accessJti, String refreshToken) {
        if (userId == null) {
            return;
        }
        LambdaUpdateWrapper<UserSession> wrapper = new LambdaUpdateWrapper<UserSession>()
                .eq(UserSession::getUserId, userId)
                .eq(UserSession::getRevoked, 0);
        if (accessJti != null) {
            wrapper.eq(UserSession::getAccessJti, accessJti);
        } else {
            Map<String, Object> claims = JwtUtil.verify(refreshToken);
            Object jti = claims == null ? null : claims.get("jti");
            if (jti == null) {
                return;
            }
            wrapper.eq(UserSession::getRefreshJti, String.valueOf(jti));
        }
        UserSession patch = new UserSession();
        patch.setRevoked(1);
        patch.setUpdateTime(LocalDateTime.now());
        sessionMapper.update(patch, wrapper);
    }

    public void revokeSession(Long id) {
        UserSession patch = new UserSession();
        patch.setRevoked(1);
        patch.setUpdateTime(LocalDateTime.now());
        patch.setId(id);
        sessionMapper.updateById(patch);
    }

    public Long requireUserId(Long userId) {
        if (userId == null) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        return userId;
    }

    public User requireUser(Long userId) {
        User user = userMapper.selectById(requireUserId(userId));
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new ApiException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        return user;
    }
}
