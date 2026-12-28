package com.agri.user.service;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OAuth state 防重放仓库：一次性校验、10 分钟过期、按发起方绑定当前账号
 */
@Component
public class OAuthStateStore {

    private static final long TTL = 10 * 60 * 1000L;

    public static class StateInfo {
        public String provider;
        public Long bindUserId;
        public long createdAt;
    }

    private final Map<String, StateInfo> states = new ConcurrentHashMap<>();

    public String create(String provider, Long bindUserId) {
        cleanExpired();
        String state = UUID.randomUUID().toString().replace("-", "");
        StateInfo info = new StateInfo();
        info.provider = provider;
        info.bindUserId = bindUserId;
        info.createdAt = System.currentTimeMillis();
        states.put(state, info);
        return state;
    }

    public StateInfo consume(String provider, String state) {
        if (state == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "缺少 OAuth state 参数");
        }
        StateInfo info = states.remove(state);
        if (info == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "授权 state 已失效，请重新发起授权");
        }
        if (System.currentTimeMillis() - info.createdAt > TTL) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "授权超时，请重新发起授权");
        }
        if (!info.provider.equalsIgnoreCase(provider)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "授权来源不匹配");
        }
        return info;
    }

    private void cleanExpired() {
        long now = System.currentTimeMillis();
        states.entrySet().removeIf(e -> now - e.getValue().createdAt > TTL);
    }
}
