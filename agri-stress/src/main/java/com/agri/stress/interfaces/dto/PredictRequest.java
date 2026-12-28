package com.agri.stress.interfaces.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 预胁迫推演请求：由 agri-env-forecast 把未来环境序列送入本服务做预判
 */
@Data
@Schema(description = "预胁迫推演请求")
public class PredictRequest {

    @NotNull
    private Long parcelId;

    private String cropName;
    private String growthStage;
    private String scenario = "NORMAL";

    @Valid
    @NotEmpty
    private List<PredictPoint> points;

    @Data
    @Schema(description = "推演点位")
    public static class PredictPoint {
        private String metricCode;
        private LocalDateTime time;
        private BigDecimal value;
    }
}
