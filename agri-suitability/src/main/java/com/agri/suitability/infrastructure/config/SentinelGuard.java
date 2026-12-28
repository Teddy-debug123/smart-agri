package com.agri.suitability.infrastructure.config;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import com.alibaba.csp.sentinel.Entry;
import com.alibaba.csp.sentinel.SphU;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import org.springframework.stereotype.Component;

import java.util.function.Supplier;

/**
 * 限流保护门面：基于 Sentinel 资源名牌念 QPS 流控
 */
@Component
public class SentinelGuard {

    public <T> T guard(String resource, Supplier<T> action) {
        Entry entry = null;
        try {
            entry = SphU.entry(resource);
            return action.get();
        } catch (BlockException e) {
            throw new ApiException(ErrorCode.RATE_LIMITED, "请求过于频繁，请稍后重试（资源：" + resource + "）");
        } finally {
            if (entry != null) {
                entry.exit();
            }
        }
    }

    public void guard(String resource, Runnable action) {
        guard(resource, () -> {
            action.run();
            return null;
        });
    }
}
