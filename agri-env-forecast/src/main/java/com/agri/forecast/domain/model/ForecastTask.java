package com.agri.forecast.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 推演任务（状态持久化，异步排队执行）
 */
@Data
@TableName("t_forecast_task")
public class ForecastTask {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String taskNo;
    private Long parcelId;
    private Integer horizonHours;
    private String scenario;
    /** QUEUED / RUNNING / DONE / FAILED */
    private String status;
    private Integer progress;
    private String confidenceLevel;
    private Integer degradeMode;
    private String resultJson;
    private String errorMsg;
    private LocalDateTime queuedAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
}
