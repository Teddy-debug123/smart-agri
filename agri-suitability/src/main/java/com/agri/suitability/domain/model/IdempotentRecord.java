package com.agri.suitability.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 命令幂等记录（Idempotency-Key）
 */
@Data
@TableName("t_idempotent_record")
public class IdempotentRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String idempotencyKey;
    private String requestType;
    private String resultRef;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
