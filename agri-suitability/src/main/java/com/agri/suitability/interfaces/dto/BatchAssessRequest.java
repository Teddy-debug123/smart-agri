package com.agri.suitability.interfaces.dto;

import lombok.Data;

import javax.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 批量评估命令
 */
@Data
public class BatchAssessRequest {

    @NotEmpty(message = "地块ID列表不能为空")
    private List<Long> parcelIds;
    private String cropName;
    private Boolean force = Boolean.FALSE;
}
