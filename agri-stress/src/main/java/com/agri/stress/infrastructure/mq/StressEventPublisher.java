package com.agri.stress.infrastructure.mq;

import com.agri.contracts.event.DomainEvent;
import com.agri.contracts.event.EventTypes;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 胁迫域事件发布器（标准信封 + 持久化消息）
 */
@Slf4j
@Component
public class StressEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public StressEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public String publish(String eventType, Object payload) {
        DomainEvent<Object> event = DomainEvent.of(eventType, EventTypes.SOURCE_STRESS, MDC.get("traceId"), payload);
        try {
            String json = objectMapper.writeValueAsString(event);
            Message message = MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                    .setContentType("application/json")
                    .setContentEncoding(StandardCharsets.UTF_8.name())
                    .setMessageId(event.getEventId())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .setHeader("agri_event_id", event.getEventId())
                    .setHeader("agri_event_type", eventType)
                    .build();
            rabbitTemplate.send(EventTypes.EXCHANGE, eventType, message);
            log.info("胁迫事件已发布 eventId={}, type={}", event.getEventId(), eventType);
        } catch (Exception e) {
            log.error("胁迫事件发布失败 type={}, err={}", eventType, e.getMessage());
        }
        return event.getEventId();
    }
}
