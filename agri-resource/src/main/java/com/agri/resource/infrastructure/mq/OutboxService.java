package com.agri.resource.infrastructure.mq;

import com.agri.contracts.event.DomainEvent;
import com.agri.contracts.event.EventTypes;
import com.agri.resource.domain.model.EventOutbox;
import com.agri.resource.infrastructure.persistence.mapper.EventOutboxMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;

/**
 * 领域事件发布入口：同事务写 Outbox，事务提交后立即投递（失败由 OutboxRelay 定时重试）
 */
@Slf4j
@Service
public class OutboxService {

    private final EventOutboxMapper outboxMapper;
    private final OutboxRelay outboxRelay;
    private final ObjectMapper objectMapper;

    public OutboxService(EventOutboxMapper outboxMapper, OutboxRelay outboxRelay, ObjectMapper objectMapper) {
        this.outboxMapper = outboxMapper;
        this.outboxRelay = outboxRelay;
        this.objectMapper = objectMapper;
    }

    /**
     * 记录领域事件并注册事务提交后的即时投递
     */
    public String publish(String eventType, Object payload) {
        String traceId = MDC.get("traceId");
        DomainEvent<Object> event = DomainEvent.of(eventType, EventTypes.SOURCE_RESOURCE, traceId, payload);
        String json;
        try {
            json = objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            throw new IllegalStateException("领域事件序列化失败: " + e.getMessage(), e);
        }
        EventOutbox outbox = new EventOutbox();
        outbox.setEventId(event.getEventId());
        outbox.setEventType(eventType);
        outbox.setRoutingKey(eventType);
        outbox.setPayload(json);
        outbox.setStatus(0);
        outbox.setRetryCount(0);
        outbox.setNextRetryTime(LocalDateTime.now());
        outbox.setTraceId(traceId);
        outbox.setCreateTime(LocalDateTime.now());
        outbox.setUpdateTime(LocalDateTime.now());
        outboxMapper.insert(outbox);

        Long outboxId = outbox.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        outboxRelay.dispatchById(outboxId);
                    } catch (Exception e) {
                        log.warn("事件即时投递失败，等待定时重试 eventId={}, err={}", event.getEventId(), e.getMessage());
                    }
                }
            });
        } else {
            outboxRelay.dispatchById(outboxId);
        }
        return event.getEventId();
    }
}
