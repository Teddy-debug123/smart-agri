package com.agri.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 农事处置任务：接收 agri-stress 处方、agri-env-forecast 调控预案等跨服务下发
 */
@Data
@TableName("t_farm_task")
public class FarmTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long farmId;

    /** 来源服务：agri-stress / agri-env-forecast */
    private String sourceService;

    /** 来源编号：诊断编号 / 推演任务编号 */
    private String sourceNo;

    private String title;

    private String content;

    /** IMMEDIATE / TODAY / NORMAL */
    private String urgency;

    /** 0-待处理 1-已完成 */
    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime finishTime;
}
