package com.agri.stress.domain.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_stress_prescription")
public class StressPrescription {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long diagnosisId;
    private Long parcelId;
    private String stressType;
    private String stressLevel;
    private String title;
    private String actionsJson;
    private String urgency;

    private String status;
    private Long assignedTo;
    private String dispatchNote;
    private LocalDateTime dispatchedAt;
    private LocalDateTime createTime;
}
