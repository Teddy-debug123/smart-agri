package com.agri.suitability.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 定时评估任务执行记录
 */
@Data
@TableName("t_schedule_task_log")
public class ScheduleTaskLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskName;
    private String triggerType;
    private Integer totalCount;
    private Integer successCount;
    private Integer skippedCount;
    private Integer failCount;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long costMs;
    private String remark;
    private LocalDateTime createTime;
}
