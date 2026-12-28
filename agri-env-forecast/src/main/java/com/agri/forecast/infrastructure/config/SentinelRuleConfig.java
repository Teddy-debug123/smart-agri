package com.agri.forecast.infrastructure.config;

import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PostConstruct;
import java.util.Collections;

/**
 * Sentinel 流控规则初始化
 */
@Slf4j
@Configuration
public class SentinelRuleConfig {

    private final ForecastProperties properties;

    public SentinelRuleConfig(ForecastProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void initFlowRules() {
        FlowRule r = new FlowRule();
        r.setResource("forecastCreate");
        r.setGrade(RuleConstant.FLOW_GRADE_QPS);
        r.setCount(properties.getSentinel().getFlowQps());
        r.setLimitApp("default");
        FlowRuleManager.loadRules(Collections.singletonList(r));
        log.info("agri-env-forecast Sentinel 流控规则已加载，QPS={}", properties.getSentinel().getFlowQps());
    }
}
