package com.agri.resource.infrastructure.config;

import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;

/**
 * 限流规则初始化：核心写链路按资源名限流（支持 Nacos 配置覆盖阈值）
 */
@Slf4j
@Configuration
public class SentinelRuleConfig {

    @Value("${agri.resource.sentinel.flow-qps:100}")
    private double flowQps;

    @PostConstruct
    public void initFlowRules() {
        List<FlowRule> rules = new ArrayList<>();
        rules.add(rule("resourceParcelCommand", Math.max(10, flowQps / 2)));
        rules.add(rule("resourceEnvReport", flowQps));
        rules.add(rule("internalBaseline", flowQps));
        FlowRuleManager.loadRules(rules);
        log.info("agri-resource Sentinel 流控规则已加载，QPS={}", flowQps);
    }

    private FlowRule rule(String resource, double count) {
        FlowRule rule = new FlowRule();
        rule.setResource(resource);
        rule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        rule.setCount(count);
        rule.setLimitApp("default");
        return rule;
    }
}
