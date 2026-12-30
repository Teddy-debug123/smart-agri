package com.agri.contracts.event;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
public class DomainEvent<T> {

    private String eventId;

    private String eventType;

    private Integer eventVersion = 1;

    private LocalDateTime occurredAt;

    private String traceId;

    private String source;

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
