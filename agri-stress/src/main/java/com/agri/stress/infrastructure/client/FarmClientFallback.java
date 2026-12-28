package com.agri.stress.infrastructure.client;

import com.agri.common.result.R;
import com.agri.stress.infrastructure.client.dto.BatchInfo;
import com.agri.stress.infrastructure.client.dto.FarmInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * agri-farm 降级：地块信息不可用时返回空，诊断使用默认作物参数
 */
@Slf4j
@Component
public class FarmClientFallback implements FallbackFactory<FarmClient> {

    @Override
    public FarmClient create(Throwable cause) {
        String reason = cause == null ? "unknown" : cause.getMessage();
        return new FarmClient() {
            @Override
            public R<FarmInfo> get(Long id) {
                log.warn("agri-farm 地块查询降级 id={}, cause={}", id, reason);
                return R.fail("地块服务暂不可用：" + reason);
            }

            @Override
            public R<List<BatchInfo>> batches(Long farmId) {
                log.warn("agri-farm 批次查询降级 farmId={}, cause={}", farmId, reason);
                return R.ok(Collections.emptyList());
            }
        };
    }
}
