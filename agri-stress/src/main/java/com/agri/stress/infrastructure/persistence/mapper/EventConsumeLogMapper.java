package com.agri.stress.infrastructure.persistence.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 事件消费幂等 Mapper
 */
@Mapper
public interface EventConsumeLogMapper {

    @Insert("INSERT IGNORE INTO t_event_consume_log (event_id, event_type, consumer, payload_hash, trace_id, status, consume_time) " +
            "VALUES (#{eventId}, #{eventType}, #{consumer}, #{payloadHash}, #{traceId}, 'DONE', NOW())")
    int insertIgnore(@Param("eventId") String eventId, @Param("eventType") String eventType,
                     @Param("consumer") String consumer, @Param("payloadHash") String payloadHash,
                     @Param("traceId") String traceId);

    @Delete("DELETE FROM t_event_consume_log WHERE consume_time < DATE_SUB(NOW(), INTERVAL #{days} DAY)")
    int deleteOlderThan(@Param("days") int days);
}
