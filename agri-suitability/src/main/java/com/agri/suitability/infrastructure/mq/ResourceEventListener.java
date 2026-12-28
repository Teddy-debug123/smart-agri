package com.agri.suitability.infrastructure.mq;

import com.agri.contracts.event.EventTypes;
import com.agri.suitability.application.ParcelRecalcDispatcher;
import com.agri.suitability.infrastructure.persistence.mapper.EventConsumeLogMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 资源域事件监听：地块更新 / 环境指标更新 → 幂等去重 → 防抖触发自动重算
 */
@Slf4j
@Component
public class ResourceEventListener {

    private final EventConsumeLogMapper consumeLogMapper;
    private final ParcelRecalcDispatcher recalcDispatcher;
    private final ObjectMapper objectMapper;

    public ResourceEventListener(EventConsumeLogMapper consumeLogMapper, ParcelRecalcDispatcher recalcDispatcher,
                                 ObjectMapper objectMapper) {
        this.consumeLogMapper = consumeLogMapper;
        this.recalcDispatcher = recalcDispatcher;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.RESOURCE_EVENT_QUEUE)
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
                log.warn("丢弃缺少 eventId 的事件消息");
                return;
            }
            int inserted = consumeLogMapper.insertIgnore(eventId, eventType, "agri-suitability", null, traceId);
            if (inserted == 0) {
                log.info("资源事件重复消费已忽略 eventId={}, type={}", eventId, eventType);
                return;
            }
            JsonNode payload = root.path("payload");
            long parcelId = payload.path("parcelId").asLong(0);
            String changeType = payload.path("changeType").asText("");
            if (parcelId <= 0) {
                log.warn("资源事件缺少 parcelId，忽略 eventId={}, type={}", eventId, eventType);
                return;
            }
            if (EventTypes.PARCEL_UPDATED.equals(eventType) && "DELETE".equalsIgnoreCase(changeType)) {
                log.info("地块已删除，跳过重算 parcelId={}", parcelId);
                return;
            }
            log.info("收到资源变更事件 eventId={}, type={}, parcelId={}, changeType={}，进入防抖重算队列",
                    eventId, eventType, parcelId, changeType);
            recalcDispatcher.schedule(parcelId, eventType);
        } catch (Exception e) {
            log.error("消费资源事件失败: {}", e.getMessage(), e);
            throw new IllegalStateException(e);
        } finally {
            if (MDC.get("spanId") == null) {
                MDC.remove("traceId");
            }
        }
    }
}
