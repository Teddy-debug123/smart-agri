package com.agri.resource.infrastructure.persistence.mapper;

import com.agri.resource.domain.model.EventOutbox;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * 领域事件发件箱 Mapper
 */
public interface EventOutboxMapper extends BaseMapper<EventOutbox> {

    @Update("UPDATE t_event_outbox SET status = #{status}, retry_count = #{retryCount}, last_error = #{lastError}, " +
            "next_retry_time = #{nextRetryTime}, update_time = NOW() WHERE event_id = #{eventId}")
    int updateStatus(@Param("eventId") String eventId, @Param("status") int status,
                     @Param("retryCount") int retryCount, @Param("lastError") String lastError,
                     @Param("nextRetryTime") LocalDateTime nextRetryTime);
}
