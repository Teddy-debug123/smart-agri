package com.agri.meteo.interfaces.dto;

import com.agri.meteo.domain.model.MeteoSpot;
import com.agri.meteo.domain.model.WeatherPoint;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 气象时序：历史实况或未来预报，points 内每点自带可信度与来源
 */
@Data
@Schema(description = "区域气象时序")
public class MeteoSeriesVO {

    private MeteoSpot region;
    @Schema(description = "HISTORY / FORECAST")
    private String kind;
    private int hours;
    private String anchor;
    private String confidence;
    private String confidenceLabel;
    private String source;
    @Schema(description = "是否为算法合成源（演示用）")
    private boolean simulated = true;
    private String note;
    private List<WeatherPoint> points;
}