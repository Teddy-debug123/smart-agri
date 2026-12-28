package com.agri.resource.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作审计记录
 */
@Data
@TableName("t_operation_audit")
public class OperationAudit {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String module;
    private String action;
    private String bizId;
    private String operator;
    private String traceId;
    private String requestSummary;
    private String result;
    private String errorMsg;
    private Long costMs;
    private String clientIp;
    private LocalDateTime createTime;
}
