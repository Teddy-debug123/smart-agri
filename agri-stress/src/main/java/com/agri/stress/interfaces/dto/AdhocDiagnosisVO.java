package com.agri.stress.interfaces.dto;

import com.agri.stress.domain.service.StressOutcome;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "沙盒胁迫诊断结论")
public class AdhocDiagnosisVO extends StressOutcome {

    @Schema(description = "是否为沙盒模拟结果", example = "true")
    private boolean simulated = true;

    private String cropName;

    private String growthStage;

    private boolean greenhouse;
}
