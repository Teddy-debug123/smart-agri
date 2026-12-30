package com.agri.suitability.interfaces.dto;

import lombok.Data;

import javax.validation.constraints.NotNull;

@Data
public class AssessRequest {

    @NotNull(message = "地块ID不能为空")
    private Long parcelId;

    private String cropName;

    private Boolean force = Boolean.FALSE;
}
