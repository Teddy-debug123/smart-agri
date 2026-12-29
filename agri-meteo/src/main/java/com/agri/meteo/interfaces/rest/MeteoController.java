package com.agri.meteo.interfaces.rest;

import com.agri.contracts.common.ApiResponse;
import com.agri.meteo.application.BoundaryAdjustService;
import com.agri.meteo.application.MeteoQueryService;
import com.agri.meteo.domain.model.MeteoSpot;
import com.agri.meteo.infrastructure.config.MeteoProperties;
import com.agri.meteo.interfaces.dto.BoundaryAdjustRequest;
import com.agri.meteo.interfaces.dto.BoundaryAdjustVO;
import com.agri.meteo.interfaces.dto.FieldSeriesVO;
import com.agri.meteo.interfaces.dto.MeteoDailyVO;
import com.agri.meteo.interfaces.dto.MeteoSeriesVO;
import com.agri.meteo.interfaces.dto.MeteoSnapshotVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 区域气象中台接口：区域解析、实况/历史/预报/逐日、首屏快照、大田样本与推演边界修正
 */
@Validated
@RestController
@Tag(name = "区域气象", description = "城市/区县检索、实况与历史、未来预报置信区间、7 日逐日、推演边界修正")
@RequestMapping("/api/v1/meteo")
public class MeteoController {

    private final MeteoQueryService queryService;
    private final BoundaryAdjustService boundaryService;
    private final MeteoProperties properties;

    public MeteoController(MeteoQueryService queryService, BoundaryAdjustService boundaryService,
                           MeteoProperties properties) {
        this.queryService = queryService;
        this.boundaryService = boundaryService;
        this.properties = properties;
    }

    @GetMapping("/resolve")
    @Operation(summary = "城市/区县模糊检索与经纬度回填")
    public ApiResponse<List<MeteoSpot>> resolve(
            @Parameter(description = "地名，支持「青岛」「黄岛」等模糊输入") @RequestParam(value = "q", required = false) String q,
            @RequestParam(value = "lat", required = false) Double lat,
            @RequestParam(value = "lon", required = false) Double lon,
            @RequestParam(value = "limit", defaultValue = "8") int limit) {
        return ApiResponse.ok(queryService.resolve(q, lat, lon, limit));
    }

    @GetMapping("/current")
    @Operation(summary = "区域实况（最近整点，可信度=权威实况）")
    public ApiResponse<MeteoSeriesVO> current(@RequestParam(value = "regionCode", required = false) String regionCode,
                                              @RequestParam(value = "district", required = false) String district,
                                              @RequestParam(value = "lat", required = false) Double lat,
                                              @RequestParam(value = "lon", required = false) Double lon) {
        MeteoSpot spot = queryService.requireSpot(regionCode, district, lat, lon);
        return ApiResponse.ok(queryService.history(spot, 1));
    }

    @GetMapping("/history")
    @Operation(summary = "历史气象时序（实况反演）")
    public ApiResponse<MeteoSeriesVO> history(@RequestParam(value = "regionCode", required = false) String regionCode,
                                              @RequestParam(value = "district", required = false) String district,
                                              @RequestParam(value = "lat", required = false) Double lat,
                                              @RequestParam(value = "lon", required = false) Double lon,
                                              @RequestParam(value = "hours", defaultValue = "48") int hours) {
        MeteoSpot spot = queryService.requireSpot(regionCode, district, lat, lon);
        return ApiResponse.ok(queryService.history(spot, hours));
    }

    @GetMapping("/forecast")
    @Operation(summary = "未来气象预报（带置信区间，超时效降为缓存兜底）")
    public ApiResponse<MeteoSeriesVO> forecast(@RequestParam(value = "regionCode", required = false) String regionCode,
                                               @RequestParam(value = "district", required = false) String district,
                                               @RequestParam(value = "lat", required = false) Double lat,
                                               @RequestParam(value = "lon", required = false) Double lon,
                                               @RequestParam(value = "hours", defaultValue = "24") int hours) {
        MeteoSpot spot = queryService.requireSpot(regionCode, district, lat, lon);
        return ApiResponse.ok(queryService.forecast(spot, hours));
    }

    @GetMapping("/daily")
    @Operation(summary = "7 日逐日气象简卡")
    public ApiResponse<List<MeteoDailyVO>> daily(@RequestParam(value = "regionCode", required = false) String regionCode,
                                                 @RequestParam(value = "district", required = false) String district,
                                                 @RequestParam(value = "lat", required = false) Double lat,
                                                 @RequestParam(value = "lon", required = false) Double lon,
                                                 @RequestParam(value = "days", defaultValue = "7") int days) {
        MeteoSpot spot = queryService.requireSpot(regionCode, district, lat, lon);
        return ApiResponse.ok(queryService.daily(spot, days));
    }

    @GetMapping("/snapshot")
    @Operation(summary = "首屏快照：实况 + 历史 + 预报 + 逐日")
    public ApiResponse<MeteoSnapshotVO> snapshot(@RequestParam(value = "regionCode", required = false) String regionCode,
                                                 @RequestParam(value = "district", required = false) String district,
                                                 @RequestParam(value = "lat", required = false) Double lat,
                                                 @RequestParam(value = "lon", required = false) Double lon,
                                                 @RequestParam(value = "historyHours", defaultValue = "48") int historyHours,
                                                 @RequestParam(value = "forecastHours", defaultValue = "24") int forecastHours,
                                                 @RequestParam(value = "days", defaultValue = "7") int days) {
        MeteoSpot spot = queryService.requireSpot(regionCode, district, lat, lon);
        return ApiResponse.ok(queryService.snapshot(spot, historyHours, forecastHours, days));
    }

    @GetMapping("/field-series")
    @Operation(summary = "大田样本：区域气象换算为四类胁迫指标（土壤墒情为推算值）")
    public ApiResponse<FieldSeriesVO> fieldSeries(@RequestParam(value = "regionCode", required = false) String regionCode,
                                                  @RequestParam(value = "district", required = false) String district,
                                                  @RequestParam(value = "lat", required = false) Double lat,
                                                  @RequestParam(value = "lon", required = false) Double lon,
                                                  @RequestParam(value = "hours", defaultValue = "48") int hours) {
        MeteoSpot spot = queryService.requireSpot(regionCode, district, lat, lon);
        return ApiResponse.ok(queryService.fieldSeries(spot, hours));
    }

    @PostMapping("/boundary/adjust")
    @Operation(summary = "推演边界修正：用区域气象修正预胁迫概率并生成预案气象联动备注")
    public ApiResponse<BoundaryAdjustVO> adjust(@RequestBody BoundaryAdjustRequest req) {
        return ApiResponse.ok(boundaryService.adjust(req));
    }

    @GetMapping("/config")
    @Operation(summary = "气象源与参数说明")
    public ApiResponse<Map<String, Object>> config() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("provider", properties.getProvider());
        map.put("synthetic", !"http".equalsIgnoreCase(properties.getProvider()));
        map.put("historyHours", properties.getHistoryHours());
        map.put("forecastHours", properties.getForecastHours());
        map.put("cacheAfterHours", properties.getCacheAfterHours());
        map.put("confidenceTiers", new String[]{"AUTHORITATIVE=权威实况", "COMMERCIAL=商业预报", "CACHE=缓存兜底"});
        map.put("note", "当前为内置合成气象源：数据由算法按地区与时间生成，用于演示微服务链路，不代表真实天气");
        return ApiResponse.ok(map);
    }
}