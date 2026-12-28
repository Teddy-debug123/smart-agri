package com.agri.user.infrastructure.mq;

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
 * 登录态广播：登录成功 / 退出登录 / 三方绑定变更
 */
@Slf4j
@Component
public class UserEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public UserEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    public void publish(String eventType, Object payload) {
        DomainEvent<Object> event = DomainEvent.of(eventType, EventTypes.SOURCE_USER, MDC.get("traceId"), payload);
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
            log.info("用户域事件已发布 type={}, eventId={}", eventType, event.getEventId());
        } catch (Exception e) {
            log.warn("用户域事件发布失败 type={}, err={}", eventType, e.getMessage());
        }
    }
}
