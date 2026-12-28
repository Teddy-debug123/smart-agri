package com.agri.contracts.event;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 统一领域事件信封（JSON Schema: domain-event.schema.json / Proto: domain_events.proto）
 */
@Data
public class DomainEvent<T> {

    /** 全局唯一事件ID，消费者据此幂等 */
    private String eventId;
    /** 事件类型，同时作为路由键 */
    private String eventType;
    /** 信封版本 */
    private Integer eventVersion = 1;
    /** 事件发生时间 */
    private LocalDateTime occurredAt;
    /** 链路追踪ID */
    private String traceId;
    /** 事件源服务 */
    private String source;
    /** 业务负载 */
    private T payload;

    public static <T> DomainEvent<T> of(String eventType, String source, String traceId, T payload) {
        DomainEvent<T> event = new DomainEvent<>();
        event.eventId = UUID.randomUUID().toString().replace("-", "");
        event.eventType = eventType;
        event.eventVersion = 1;
        event.occurredAt = LocalDateTime.now();
        event.traceId = traceId;
        event.source = source;
        event.payload = payload;
        return event;
    }
}
