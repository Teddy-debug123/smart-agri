package com.agri.suitability.infrastructure.config;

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
 * 限流规则初始化：评估命令接口按资源名限流
 */
@Slf4j
@Configuration
public class SentinelRuleConfig {

    @Value("${agri.suitability.sentinel.flow-qps:50}")
    private double flowQps;

    @PostConstruct
    public void initFlowRules() {
        List<FlowRule> rules = new ArrayList<>();
        FlowRule assess = new FlowRule();
        assess.setResource("suitabilityAssess");
        assess.setGrade(RuleConstant.FLOW_GRADE_QPS);
        assess.setCount(flowQps);
        assess.setLimitApp("default");
        rules.add(assess);
        FlowRuleManager.loadRules(rules);
        log.info("agri-suitability Sentinel 流控规则已加载，QPS={}", flowQps);
    }
}
