package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 领域事件发件箱（Outbox）
 */
@Data
@TableName("t_event_outbox")
public class EventOutbox {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String eventId;
    private String eventType;
    private String routingKey;
    private String payload;
    /** 0-待投递 1-已投递 2-投递失败 */
    private Integer status;
    private Integer retryCount;
    private LocalDateTime nextRetryTime;
    private String lastError;
    private String traceId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
