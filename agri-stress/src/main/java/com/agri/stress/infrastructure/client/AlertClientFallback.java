package com.agri.stress.infrastructure.client;

import com.agri.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * agri-alert 降级：告警写入失败仅记录日志，不阻断诊断主流程
 */
@Slf4j
@Component
public class AlertClientFallback implements FallbackFactory<AlertClient> {

    @Override
    public AlertClient create(Throwable cause) {
        String reason = cause == null ? "unknown" : cause.getMessage();
        return new AlertClient() {
            @Override
            public R<Map<String, Object>> create(Map<String, Object> body) {
                log.warn("agri-alert 胁迫告警写入降级, cause={}", reason);
                return R.fail("告警服务暂不可用：" + reason);
            }
        };
    }
}
