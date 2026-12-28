package com.agri.user.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.agri.common.exception.BizException;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.exception.ApiException;
import com.agri.user.config.UserSecurityProperties;
import com.agri.user.entity.User;
import com.agri.user.entity.UserOAuth;
import com.agri.user.infrastructure.mq.UserEventPublisher;
import com.agri.user.interfaces.dto.ChangePasswordRequest;
import com.agri.user.interfaces.dto.LoginRequest;
import com.agri.user.interfaces.dto.RegisterRequest;
import com.agri.user.interfaces.dto.ResetPasswordRequest;
import com.agri.user.mapper.UserMapper;
import com.agri.user.mapper.UserOAuthMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 账号体系：注册、登录、会话刷新、找回密码、资料与三方绑定视图
 */
@Service
public class AuthService {

    private final UserMapper userMapper;
    private final UserOAuthMapper oauthMapper;
    private final TokenService tokenService;
    private final UserEventPublisher eventPublisher;
    private final UserSecurityProperties properties;

    /** 找回密码验证码（演示环境内存态；生产替换为短信服务 + Redis） */
    private final Map<String, CodeEntry> resetCodes = new ConcurrentHashMap<>();

    public AuthService(UserMapper userMapper, UserOAuthMapper oauthMapper, TokenService tokenService,
                       UserEventPublisher eventPublisher, UserSecurityProperties properties) {
        this.userMapper = userMapper;
        this.oauthMapper = oauthMapper;
        this.tokenService = tokenService;
        this.eventPublisher = eventPublisher;
        this.properties = properties;
    }

    private static class CodeEntry {
        String code;
        long expireAt;
    }

    public Map<String, Object> register(RegisterRequest req) {
        String username = req.getUsername().trim();
        Integer exists = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (exists != null && exists > 0) {
            throw new BizException("该账号已被注册");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(DigestUtil.md5Hex(req.getPassword()));
        user.setNickname(blankToNull(req.getNickname()) == null ? username : req.getNickname().trim());
        user.setRealName(blankToNull(req.getRealName()));
        user.setPhone(blankToNull(req.getPhone()));
        user.setFarmName(blankToNull(req.getFarmName()));
        user.setRole(1);
        user.setStatus(1);
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.insert(user);
        return loginResult(user, "PASSWORD");
    }

    public Map<String, Object> login(LoginRequest req) {
        String account = req.getUsername() == null ? "" : req.getUsername().trim();
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, account)
                .or()
                .eq(User::getPhone, account)
                .last("limit 1"));
        if (user == null) {
            throw new BizException("账号不存在，请先注册");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new ApiException(ErrorCode.FORBIDDEN, "账号已被禁用，请联系管理员");
        }
        if (!DigestUtil.md5Hex(req.getPassword()).equals(user.getPassword())) {
            throw new BizException("密码错误");
        }
        return loginResult(user, "PASSWORD");
    }

    public Map<String, Object> loginResult(User user, String channel) {
        Map<String, Object> tokens = tokenService.issue(user);
        Map<String, Object> result = new LinkedHashMap<>(tokens);
        result.put("user", profile(user.getId()));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", user.getId());
        payload.put("username", user.getUsername());
        payload.put("role", user.getRole());
        payload.put("channel", channel);
        eventPublisher.publish(EventTypes.USER_LOGIN, payload);
        return result;
    }

    public Map<String, Object> profile(Long userId) {
        User user = tokenService.requireUser(userId);
        Map<String, Object> vo = new LinkedHashMap<>();
        vo.put("id", user.getId());
        vo.put("username", user.getUsername());
        vo.put("nickname", displayName(user));
        vo.put("displayName", displayName(user));
        vo.put("realName", user.getRealName());
        vo.put("avatar", user.getAvatar());
        vo.put("phone", user.getPhone());
        Integer role = user.getRole() == null ? 1 : user.getRole();
        vo.put("role", role);
        vo.put("roleLabel", role == 2 ? "管理员" : "农户");
        vo.put("farmName", user.getFarmName());
        vo.put("createTime", user.getCreateTime());
        List<Map<String, Object>> bindings = bindings(userId);
        vo.put("bindings", bindings);
        Map<String, Boolean> bound = new LinkedHashMap<>();
        bound.put("QQ", bindings.stream().anyMatch(b -> "QQ".equals(b.get("provider")) && Boolean.TRUE.equals(b.get("bound"))));
        bound.put("WECHAT", bindings.stream().anyMatch(b -> "WECHAT".equals(b.get("provider")) && Boolean.TRUE.equals(b.get("bound"))));
        vo.put("bound", bound);
        return vo;
    }

    public List<Map<String, Object>> bindings(Long userId) {
        List<UserOAuth> rows = oauthMapper.selectList(new LambdaQueryWrapper<UserOAuth>()
                .eq(UserOAuth::getUserId, userId));
        List<Map<String, Object>> list = new ArrayList<>();
        for (String provider : new String[]{"QQ", "WECHAT"}) {
            UserOAuth hit = rows.stream().filter(r -> provider.equalsIgnoreCase(r.getProvider())).findFirst().orElse(null);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("provider", provider);
            item.put("label", "QQ".equals(provider) ? "QQ" : "微信");
            item.put("bound", hit != null);
            item.put("nickname", hit == null ? null : hit.getNickname());
            item.put("bindTime", hit == null ? null : hit.getBindTime());
            list.add(item);
        }
        return list;
    }

    @Transactional
    public Map<String, Object> changePassword(Long userId, ChangePasswordRequest req) {
        User user = tokenService.requireUser(userId);
        if (!DigestUtil.md5Hex(req.getOldPassword()).equals(user.getPassword())) {
            throw new BizException("原密码不正确");
        }
        if (req.getNewPassword() == null || req.getNewPassword().length() < 6) {
            throw new BizException("新密码至少 6 位");
        }
        User patch = new User();
        patch.setId(user.getId());
        patch.setPassword(DigestUtil.md5Hex(req.getNewPassword()));
        patch.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(patch);
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "密码已更新，请重新登录");
        return result;
    }

    public Map<String, Object> requestResetCode(String username) {
        if (username == null || username.trim().isEmpty()) {
            throw new BizException("请输入账号");
        }
        String account = username.trim();
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, account).last("limit 1"));
        if (user == null) {
            // 不暴露账号是否存在
            return resetCodeResult(null);
        }
        CodeEntry entry = new CodeEntry();
        entry.code = String.format("%06d", ThreadLocalRandom.current().nextInt(0, 1_000_000));
        entry.expireAt = System.currentTimeMillis() + Math.max(1, properties.getReset().getExpireMinutes()) * 60_000L;
        resetCodes.put(account, entry);
        return resetCodeResult(properties.getReset().isExposeCode() ? entry.code : null);
    }

    private Map<String, Object> resetCodeResult(String code) {
        Map<String, Object> result = new HashMap<>();
        result.put("sent", true);
        result.put("message", code == null ? "若账号存在，验证码已发送至绑定手机号" : "演示环境验证码已生成");
        if (code != null) {
            result.put("demoCode", code);
        }
        return result;
    }

    public Map<String, Object> resetPassword(ResetPasswordRequest req) {
        String account = req.getUsername() == null ? "" : req.getUsername().trim();
        CodeEntry entry = resetCodes.get(account);
        if (entry == null || entry.expireAt < System.currentTimeMillis() || !entry.code.equals(req.getCode())) {
            throw new BizException("验证码错误或已过期");
        }
        if (req.getNewPassword() == null || req.getNewPassword().length() < 6) {
            throw new BizException("新密码至少 6 位");
        }
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, account).last("limit 1"));
        if (user == null) {
            throw new BizException("账号不存在");
        }
        User patch = new User();
        patch.setId(user.getId());
        patch.setPassword(DigestUtil.md5Hex(req.getNewPassword()));
        patch.setUpdateTime(LocalDateTime.now());
        userMapper.updateById(patch);
        resetCodes.remove(account);
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "密码已重置，请使用新密码登录");
        return result;
    }

    public void logout(Long userId, String accessJti, String refreshToken) {
        tokenService.revoke(userId, accessJti, refreshToken);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", userId);
        payload.put("reason", "LOGOUT");
        eventPublisher.publish(EventTypes.USER_LOGOUT, payload);
    }

    public static String displayName(User user) {
        if (user == null) {
            return "";
        }
        if (user.getNickname() != null && !user.getNickname().isEmpty()) {
            return user.getNickname();
        }
        if (user.getRealName() != null && !user.getRealName().isEmpty()) {
            return user.getRealName();
        }
        return user.getUsername();
    }

    private static String blankToNull(String v) {
        return v == null || v.trim().isEmpty() ? null : v.trim();
    }
}
