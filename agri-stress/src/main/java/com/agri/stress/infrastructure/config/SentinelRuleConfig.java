package com.agri.stress.infrastructure.config;

import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;

/**
 * Sentinel 流控规则初始化
 */
@Slf4j
@Configuration
public class SentinelRuleConfig {

    private final StressToleranceProperties properties;

    public SentinelRuleConfig(StressToleranceProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void initFlowRules() {
        List<FlowRule> rules = new ArrayList<>();
        FlowRule r = new FlowRule();
        r.setResource("stressDiagnose");
        r.setGrade(RuleConstant.FLOW_GRADE_QPS);
        r.setCount(properties.getSentinel().getFlowQps());
        r.setLimitApp("default");
        rules.add(r);
        FlowRuleManager.loadRules(rules);
        log.info("agri-stress Sentinel 流控规则已加载，QPS={}", properties.getSentinel().getFlowQps());
    }
}
