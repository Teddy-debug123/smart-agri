package com.agri.stress.infrastructure.mq;

import com.agri.contracts.event.EventTypes;
import com.agri.stress.application.StressCommandService;
import com.agri.stress.infrastructure.config.StressToleranceProperties;
import com.agri.stress.infrastructure.persistence.mapper.EventConsumeLogMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 环境时序事件订阅：幂等去重 + 地块级防抖 → 异步触发实时流式诊断
 */
@Slf4j
@Component
public class EnvEventSubscriber {

    private final EventConsumeLogMapper consumeLogMapper;
    private final StressCommandService commandService;
    private final StressToleranceProperties properties;
    private final ObjectMapper objectMapper;
    private final Map<Long, Long> lastTriggerAt = new ConcurrentHashMap<>();

    public EnvEventSubscriber(EventConsumeLogMapper consumeLogMapper, StressCommandService commandService,
                              StressToleranceProperties properties, ObjectMapper objectMapper) {
        this.consumeLogMapper = consumeLogMapper;
        this.commandService = commandService;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.ENV_EVENT_QUEUE)
    public void onMessage(Message message) {
        try {
            String body = new String(message.getBody(), StandardCharsets.UTF_8);
            JsonNode root = objectMapper.readTree(body);
            String eventId = root.path("eventId").asText();
            String eventType = root.path("eventType").asText();
            String traceId = root.path("traceId").asText(null);
            if (traceId != null) {
                MDC.put("traceId", traceId);
            }
            if (eventId.isEmpty()) {
                return;
            }
            int inserted = consumeLogMapper.insertIgnore(eventId, eventType, "agri-stress", null, traceId);
            if (inserted == 0) {
                return;
            }
            long parcelId = root.path("payload").path("parcelId").asLong(0);
            if (parcelId <= 0) {
                return;
            }
            long now = System.currentTimeMillis();
            Long last = lastTriggerAt.get(parcelId);
            long debounceMs = properties.getMqDebounceSeconds() * 1000L;
            if (last != null && now - last < debounceMs) {
                log.info("地块 {} 实时诊断处于防抖窗口，跳过本次事件", parcelId);
                return;
            }
            lastTriggerAt.put(parcelId, now);
            commandService.diagnoseAsync(parcelId, "REALTIME");
            log.info("已提交实时胁迫诊断 parcelId={}, eventType={}", parcelId, eventType);
        } catch (Exception e) {
            log.error("消费环境事件失败: {}", e.getMessage(), e);
            throw new IllegalStateException(e);
        } finally {
            MDC.remove("traceId");
        }
    }
}
