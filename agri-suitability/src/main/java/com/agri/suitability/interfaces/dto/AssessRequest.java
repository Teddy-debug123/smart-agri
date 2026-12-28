package com.agri.suitability.interfaces.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 手动触发评估命令
 */
@Data
public class AssessRequest {

    @NotNull(message = "地块ID不能为空")
    private Long parcelId;
    /** 主评作物，缺省取地块当前作物 */
    private String cropName;
    /** 是否强制生成新评估记录（false 时基线版本未变化则幂等返回历史结果） */
    private Boolean force = Boolean.FALSE;
}
