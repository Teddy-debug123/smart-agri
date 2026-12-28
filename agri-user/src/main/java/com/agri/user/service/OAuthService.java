package com.agri.user.service;

import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.agri.common.exception.BizException;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.exception.ApiException;
import com.agri.user.config.UserSecurityProperties;
import com.agri.user.entity.User;
import com.agri.user.entity.UserOAuth;
import com.agri.user.infrastructure.mq.UserEventPublisher;
import com.agri.user.mapper.UserMapper;
import com.agri.user.mapper.UserOAuthMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * QQ 开放平台 / 微信开放平台 OAuth2.0 授权登录与三方账号绑定
 */
@Slf4j
@Service
public class OAuthService {

    private static final String QQ_AUTHORIZE = "https://graph.qq.com/oauth2.0/authorize";
    private static final String QQ_TOKEN = "https://graph.qq.com/oauth2.0/token";
    private static final String QQ_ME = "https://graph.qq.com/oauth2.0/me";
    private static final String QQ_USERINFO = "https://graph.qq.com/user/get_user_info";
    private static final String WECHAT_TOKEN = "https://api.weixin.qq.com/sns/oauth2/access_token";
    private static final String WECHAT_USERINFO = "https://api.weixin.qq.com/sns/userinfo";

    private final UserSecurityProperties properties;
    private final UserMapper userMapper;
    private final UserOAuthMapper oauthMapper;
    private final TokenService tokenService;
    private final AuthService authService;
    private final OAuthStateStore stateStore;
    private final UserEventPublisher eventPublisher;

    public OAuthService(UserSecurityProperties properties, UserMapper userMapper, UserOAuthMapper oauthMapper,
                        TokenService tokenService, AuthService authService, OAuthStateStore stateStore,
                        UserEventPublisher eventPublisher) {
        this.properties = properties;
        this.userMapper = userMapper;
        this.oauthMapper = oauthMapper;
        this.tokenService = tokenService;
        this.authService = authService;
        this.stateStore = stateStore;
        this.eventPublisher = eventPublisher;
    }

    private static class OAuthUserInfo {
        String openId;
        String unionId;
        String nickname;
        String avatar;
    }

    public Map<String, Object> providers() {
        Map<String, Object> qq = new LinkedHashMap<>();
        qq.put("provider", "QQ");
        qq.put("label", "QQ");
        qq.put("configured", configured("QQ"));
        qq.put("simulated", !configured("QQ"));
        Map<String, Object> wechat = new LinkedHashMap<>();
        wechat.put("provider", "WECHAT");
        wechat.put("label", "微信");
        wechat.put("configured", configured("WECHAT"));
        wechat.put("simulated", !configured("WECHAT"));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("QQ", qq);
        result.put("WECHAT", wechat);
        result.put("mode", configured("QQ") || configured("WECHAT") ? "LIVE" : "SIMULATED");
        return result;
    }

    public boolean configured(String provider) {
        if ("QQ".equalsIgnoreCase(provider)) {
            return hasText(properties.getOauth().getQq().getAppId()) && hasText(properties.getOauth().getQq().getAppKey());
        }
        return hasText(properties.getOauth().getWechat().getAppId()) && hasText(properties.getOauth().getWechat().getAppSecret());
    }

    /**
     * 生成授权地址；未配置 appId 时进入演示授权模式（前端展示模拟扫码）
     */
    public Map<String, Object> authorize(String provider, Long bindUserId) {
        String p = normalize(provider);
        String state = stateStore.create(p, bindUserId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("provider", p);
        result.put("state", state);
        result.put("simulated", !configured(p));
        if (configured(p)) {
            result.put("authorizeUrl", "QQ".equals(p) ? qqAuthorizeUrl(state) : wechatAuthorizeUrl(state));
        }
        return result;
    }

    private String qqAuthorizeUrl(String state) {
        UserSecurityProperties.Qq qq = properties.getOauth().getQq();
        return QQ_AUTHORIZE + "?response_type=code"
                + "&client_id=" + qq.getAppId()
                + "&redirect_uri=" + encode(qq.getRedirectUri())
                + "&state=" + state
                + "&scope=get_user_info";
    }

    private String wechatAuthorizeUrl(String state) {
        UserSecurityProperties.Wechat wx = properties.getOauth().getWechat();
        return wx.getQrConnectUrl() + "?appid=" + wx.getAppId()
                + "&redirect_uri=" + encode(wx.getRedirectUri())
                + "&response_type=code&scope=snsapi_login"
                + "&state=" + state + "#wechat_redirect";
    }

    /**
     * 授权回调：已绑定则登录，未绑定且非绑定流程则自动注册主账号
     */
    @Transactional
    public Map<String, Object> callback(String provider, String code, String state) {
        String p = normalize(provider);
        OAuthStateStore.StateInfo stateInfo = stateStore.consume(p, state);
        OAuthUserInfo info = configured(p) ? exchange(p, code) : simulated(p, stateInfo.bindUserId);
        if (info.openId == null) {
            throw new ApiException(ErrorCode.DEPENDENCY_DEGRADED, "第三方未返回 openid，授权失败");
        }

        UserOAuth binding = oauthMapper.selectOne(new LambdaQueryWrapper<UserOAuth>()
                .eq(UserOAuth::getProvider, p)
                .eq(UserOAuth::getOpenId, info.openId)
                .last("limit 1"));

        if (binding != null) {
            if (stateInfo.bindUserId != null && !stateInfo.bindUserId.equals(binding.getUserId())) {
                throw new ApiException(ErrorCode.CONFLICT, "该" + label(p) + "账号已绑定其他主账号");
            }
            User user = userMapper.selectById(binding.getUserId());
            if (user == null) {
                throw new BizException("绑定关系异常，请联系管理员");
            }
            touchBinding(binding, info);
            if (stateInfo.bindUserId != null) {
                return boundResult(user, p, false);
            }
            Map<String, Object> result = new LinkedHashMap<>(authService.loginResult(user, p));
            result.put("provider", p);
            result.put("created", false);
            result.put("bound", true);
            return result;
        }

        if (stateInfo.bindUserId != null) {
            User current = tokenService.requireUser(stateInfo.bindUserId);
            saveBinding(current.getId(), p, info);
            return boundResult(current, p, true);
        }

        User created = createOAuthUser(p, info);
        saveBinding(created.getId(), p, info);
        Map<String, Object> result = new LinkedHashMap<>(authService.loginResult(created, p));
        result.put("provider", p);
        result.put("created", true);
        result.put("bound", true);
        return result;
    }

    private Map<String, Object> boundResult(User user, String provider, boolean newBind) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("provider", provider);
        result.put("bound", true);
        result.put("created", false);
        result.put("newBind", newBind);
        result.put("user", authService.profile(user.getId()));
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", user.getId());
        payload.put("provider", provider);
        payload.put("action", newBind ? "BIND" : "REBIND");
        eventPublisher.publish(EventTypes.USER_OAUTH_BOUND, payload);
        return result;
    }

    @Transactional
    public Map<String, Object> unbind(String provider, Long userId) {
        String p = normalize(provider);
        User user = tokenService.requireUser(userId);
        int removed = oauthMapper.delete(new LambdaQueryWrapper<UserOAuth>()
                .eq(UserOAuth::getUserId, user.getId())
                .eq(UserOAuth::getProvider, p));
        if (removed == 0) {
            throw new BizException("尚未绑定该第三方账号");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", user.getId());
        payload.put("provider", p);
        payload.put("action", "UNBIND");
        eventPublisher.publish(EventTypes.USER_OAUTH_BOUND, payload);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("bindings", authService.bindings(userId));
        return result;
    }

    private User createOAuthUser(String provider, OAuthUserInfo info) {
        String suffix = info.openId.length() > 6 ? info.openId.substring(info.openId.length() - 6) : info.openId;
        String base = provider.toLowerCase() + "_" + suffix;
        String username = base;
        int seq = 0;
        while (userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username)) > 0) {
            username = base + "_" + (++seq);
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(DigestUtil.md5Hex("oauth-" + ThreadLocalRandom.current().nextLong()));
        user.setNickname(hasText(info.nickname) ? info.nickname : label(provider) + "用户");
        user.setAvatar(info.avatar);
        user.setRole(1);
        user.setStatus(1);
        user.setFarmName("三方授权账号");
        user.setCreateTime(LocalDateTime.now());
        user.setUpdateTime(LocalDateTime.now());
        userMapper.insert(user);
        return user;
    }

    private void saveBinding(Long userId, String provider, OAuthUserInfo info) {
        UserOAuth entity = new UserOAuth();
        entity.setUserId(userId);
        entity.setProvider(provider);
        entity.setOpenId(info.openId);
        entity.setUnionId(info.unionId);
        entity.setNickname(info.nickname);
        entity.setAvatar(info.avatar);
        entity.setBindTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        oauthMapper.insert(entity);
    }

    private void touchBinding(UserOAuth binding, OAuthUserInfo info) {
        UserOAuth patch = new UserOAuth();
        patch.setId(binding.getId());
        patch.setNickname(info.nickname);
        patch.setAvatar(info.avatar);
        if (info.unionId != null) {
            patch.setUnionId(info.unionId);
        }
        patch.setUpdateTime(LocalDateTime.now());
        oauthMapper.updateById(patch);
    }

    /* ---------------- 第三方协议对接 ---------------- */

    private OAuthUserInfo exchange(String provider, String code) {
        if (!hasText(code)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "缺少授权码 code");
        }
        try {
            return "QQ".equals(provider) ? exchangeQq(code) : exchangeWechat(code);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            log.error("第三方授权换取用户信息失败 provider={}, err={}", provider, e.getMessage());
            throw new ApiException(ErrorCode.DEPENDENCY_DEGRADED, "第三方授权服务暂不可用");
        }
    }

    private OAuthUserInfo exchangeQq(String code) {
        UserSecurityProperties.Qq qq = properties.getOauth().getQq();
        Map<String, Object> tokenParams = new HashMap<>();
        tokenParams.put("grant_type", "authorization_code");
        tokenParams.put("client_id", qq.getAppId());
        tokenParams.put("client_secret", qq.getAppKey());
        tokenParams.put("code", code);
        tokenParams.put("redirect_uri", qq.getRedirectUri());
        tokenParams.put("fmt", "json");
        JSONObject tokenJson = JSONUtil.parseObj(HttpUtil.get(QQ_TOKEN, tokenParams, 6000));
        String accessToken = tokenJson.getStr("access_token");
        if (!hasText(accessToken)) {
            throw new ApiException(ErrorCode.DEPENDENCY_DEGRADED, "QQ 授权失败：" + tokenJson.getStr("error_description", "access_token 获取失败"));
        }
        JSONObject me = JSONUtil.parseObj(HttpUtil.get(QQ_ME + "?access_token=" + accessToken + "&fmt=json", 6000));
        String openId = me.getStr("openid");
        if (!hasText(openId)) {
            throw new ApiException(ErrorCode.DEPENDENCY_DEGRADED, "QQ 授权失败：openid 获取失败");
        }
        Map<String, Object> userParams = new HashMap<>();
        userParams.put("access_token", accessToken);
        userParams.put("oauth_consumer_key", qq.getAppId());
        userParams.put("openid", openId);
        JSONObject user = JSONUtil.parseObj(HttpUtil.get(QQ_USERINFO, userParams, 6000));
        OAuthUserInfo info = new OAuthUserInfo();
        info.openId = openId;
        info.nickname = user.getStr("nickname");
        info.avatar = user.getStr("figureurl_qq_2");
        return info;
    }

    private OAuthUserInfo exchangeWechat(String code) {
        UserSecurityProperties.Wechat wx = properties.getOauth().getWechat();
        String tokenUrl = WECHAT_TOKEN + "?appid=" + wx.getAppId() + "&secret=" + wx.getAppSecret()
                + "&code=" + code + "&grant_type=authorization_code";
        JSONObject tokenJson = JSONUtil.parseObj(HttpUtil.get(tokenUrl, 6000));
        if (tokenJson.getInt("errcode", 0) != 0) {
            throw new ApiException(ErrorCode.DEPENDENCY_DEGRADED, "微信授权失败：" + tokenJson.getStr("errmsg"));
        }
        String accessToken = tokenJson.getStr("access_token");
        String openId = tokenJson.getStr("openid");
        JSONObject user = JSONUtil.parseObj(HttpUtil.get(WECHAT_USERINFO + "?access_token=" + accessToken
                + "&openid=" + openId + "&lang=zh_CN", 6000));
        OAuthUserInfo info = new OAuthUserInfo();
        info.openId = openId;
        info.unionId = user.getStr("unionid");
        info.nickname = user.getStr("nickname");
        info.avatar = user.getStr("headimgurl");
        return info;
    }

    /**
     * 演示授权：appId 未配置时生成模拟 openid
     * 登录流程用共享演示账号（自动注册）；绑定流程按主账号隔离，避免演示账号之间互相冲突
     */
    private OAuthUserInfo simulated(String provider, Long bindUserId) {
        OAuthUserInfo info = new OAuthUserInfo();
        info.openId = bindUserId != null ? "SIM_" + provider + "_U" + bindUserId : "SIM_" + provider + "_DEMO";
        info.nickname = "演示" + label(provider) + "账号";
        info.avatar = "";
        return info;
    }

    private static String normalize(String provider) {
        String p = provider == null ? "" : provider.trim().toUpperCase();
        if (!"QQ".equals(p) && !"WECHAT".equals(p)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "不支持的第三方登录渠道：" + provider);
        }
        return p;
    }

    private static String label(String provider) {
        return "QQ".equals(provider) ? "QQ" : "微信";
    }

    private static String encode(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
    }

    private static boolean hasText(String v) {
        return v != null && !v.trim().isEmpty();
    }
}
