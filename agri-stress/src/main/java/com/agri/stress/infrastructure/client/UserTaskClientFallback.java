package com.agri.stress.infrastructure.client;

import com.agri.common.result.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * agri-user 降级：处方下发失败时保留待下发状态，可由运营端重试
 */
@Slf4j
@Component
public class UserTaskClientFallback implements FallbackFactory<UserTaskClient> {

    @Override
    public UserTaskClient create(Throwable cause) {
        String reason = cause == null ? "unknown" : cause.getMessage();
        return new UserTaskClient() {
            @Override
            public R<Map<String, Object>> createTask(Map<String, Object> body) {
                log.warn("agri-user 农事任务下发降级, cause={}", reason);
                return R.fail("用户服务暂不可用：" + reason);
            }
        };
    }
}
