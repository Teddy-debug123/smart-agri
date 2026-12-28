package com.agri.resource.infrastructure.mq;

import com.agri.contracts.dto.SuitabilityBindingDTO;
import com.agri.contracts.event.EventTypes;
import com.agri.contracts.event.SuitabilityEvaluatedPayload;
import com.agri.resource.application.SuitabilityBindingService;
import com.agri.resource.infrastructure.persistence.mapper.EventConsumeLogMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 消费 agri-suitability 评估结果事件：与 Feign 回写互为兜底，基于 eventId 幂等
 */
@Slf4j
@Component
public class ResourceSuitabilityEventListener {

    private final EventConsumeLogMapper consumeLogMapper;
    private final SuitabilityBindingService bindingService;
    private final ObjectMapper objectMapper;

    public ResourceSuitabilityEventListener(EventConsumeLogMapper consumeLogMapper,
                                            SuitabilityBindingService bindingService,
                                            ObjectMapper objectMapper) {
        this.consumeLogMapper = consumeLogMapper;
        this.bindingService = bindingService;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = RabbitConfig.RESULT_QUEUE)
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
            int inserted = consumeLogMapper.insertIgnore(eventId, eventType, "agri-resource", traceId);
            if (inserted == 0) {
                log.info("事件重复消费已忽略 eventId={}, type={}", eventId, eventType);
                return;
            }
            if (EventTypes.SUITABILITY_EVALUATED.equals(eventType)) {
                SuitabilityEvaluatedPayload payload = objectMapper.treeToValue(root.path("payload"), SuitabilityEvaluatedPayload.class);
                SuitabilityBindingDTO dto = new SuitabilityBindingDTO();
                dto.setParcelId(payload.getParcelId());
                dto.setAssessmentId(payload.getAssessmentId());
                dto.setAssessmentNo(payload.getAssessmentNo());
                dto.setCropName(payload.getCropName());
                dto.setTotalScore(payload.getTotalScore());
                dto.setGrade(payload.getGrade());
                dto.setRiskLevel(payload.getRiskLevel());
                dto.setRiskCount(payload.getRiskCount());
                dto.setRecommendedCrop(payload.getRecommendedCrop());
                dto.setZoneType(payload.getZoneType());
                dto.setEvaluatedAt(payload.getEvaluatedAt());
                dto.setAssessmentVersion(payload.getAssessmentVersion());
                bindingService.upsertBinding(dto, "EVENT", traceId);
                log.info("评估结果事件已回写绑定 parcelId={}, assessmentNo={}", payload.getParcelId(), payload.getAssessmentNo());
            } else if (EventTypes.RISK_WARNING.equals(eventType)) {
                log.warn("收到适宜性风险预警事件 eventId={}, payload={}", eventId, root.path("payload"));
            }
        } catch (Exception e) {
            log.error("消费适宜性结果事件失败: {}", e.getMessage(), e);
            throw new IllegalStateException(e);
        } finally {
            if (MDC.get("spanId") == null) {
                MDC.remove("traceId");
            }
        }
    }
}
