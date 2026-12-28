package com.agri.resource.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

/**
 * 事件消费幂等 Mapper（INSERT IGNORE 以 event_id 主键去重）
 */
public interface EventConsumeLogMapper {

    @Insert("INSERT IGNORE INTO t_event_consume_log (event_id, event_type, consumer, trace_id, consume_time) " +
            "VALUES (#{eventId}, #{eventType}, #{consumer}, #{traceId}, NOW())")
    int insertIgnore(@Param("eventId") String eventId, @Param("eventType") String eventType,
                     @Param("consumer") String consumer, @Param("traceId") String traceId);
}
