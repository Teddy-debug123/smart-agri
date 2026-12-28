package com.agri.forecast.application;

import com.agri.forecast.domain.model.ForecastPlan;
import com.agri.forecast.domain.model.ForecastSeries;
import com.agri.forecast.domain.model.ForecastTask;
import com.agri.forecast.domain.model.StressPrecheck;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastPlanMapper;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastSeriesMapper;
import com.agri.forecast.infrastructure.persistence.mapper.ForecastTaskMapper;
import com.agri.forecast.infrastructure.persistence.mapper.StressPrecheckMapper;
import com.agri.forecast.interfaces.dto.TaskVO;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.common.PageQuery;
import com.agri.contracts.common.PageResult;
import com.agri.contracts.exception.ApiException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 推演查询服务（读侧）
 */
@Service
public class ForecastQueryService {

    private static final Map<String, String> SORT_WHITELIST = new LinkedHashMap<>();

    static {
        SORT_WHITELIST.put("id", "id");
        SORT_WHITELIST.put("queuedAt", "queued_at");
        SORT_WHITELIST.put("finishedAt", "finished_at");
    }

    private final ForecastTaskMapper taskMapper;
    private final ForecastSeriesMapper seriesMapper;
    private final StressPrecheckMapper precheckMapper;
    private final ForecastPlanMapper planMapper;

    public ForecastQueryService(ForecastTaskMapper taskMapper, ForecastSeriesMapper seriesMapper,
                                StressPrecheckMapper precheckMapper, ForecastPlanMapper planMapper) {
        this.taskMapper = taskMapper;
        this.seriesMapper = seriesMapper;
        this.precheckMapper = precheckMapper;
        this.planMapper = planMapper;
    }

    public PageResult<TaskVO> page(PageQuery query, Long parcelId, String status) {
        int pageNo = query.safePage();
        int pageSize = query.safeSize();
        String sort = query.resolveSort(SORT_WHITELIST, "id,desc");
        LambdaQueryWrapper<ForecastTask> wrapper = new LambdaQueryWrapper<ForecastTask>()
                .eq(parcelId != null, ForecastTask::getParcelId, parcelId)
                .eq(status != null && !status.isEmpty(), ForecastTask::getStatus, status)
                .last("ORDER BY " + sort);
        Page<ForecastTask> result = taskMapper.selectPage(new Page<>(pageNo, pageSize), wrapper);
        List<TaskVO> records = result.getRecords().stream()
                .map(t -> ForecastAssembler.toVO(t, seriesOf(t.getId()), prechecksOf(t.getId()), plansOf(t.getId())))
                .collect(Collectors.toList());
        return PageResult.of(records, result.getTotal(), pageNo, pageSize, sort);
    }

    public TaskVO detail(Long id) {
        ForecastTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "推演任务不存在：" + id);
        }
        return ForecastAssembler.toVO(task, seriesOf(id), prechecksOf(id), plansOf(id));
    }

    public TaskVO latest(Long parcelId) {
        List<ForecastTask> list = taskMapper.selectList(new LambdaQueryWrapper<ForecastTask>()
                .eq(ForecastTask::getParcelId, parcelId)
                .eq(ForecastTask::getStatus, "DONE")
                .orderByDesc(ForecastTask::getId)
                .last("limit 1"));
        return list.isEmpty() ? null
                : ForecastAssembler.toVO(list.get(0), seriesOf(list.get(0).getId()),
                prechecksOf(list.get(0).getId()), plansOf(list.get(0).getId()));
    }

    public List<TaskVO.PlanVO> plans(Long taskId) {
        return plansOf(taskId).stream().map(ForecastAssembler::toPlanVO).collect(Collectors.toList());
    }

    public Map<String, Object> overview() {
        List<ForecastTask> recent = taskMapper.selectList(new LambdaQueryWrapper<ForecastTask>()
                .orderByDesc(ForecastTask::getId).last("limit 200"));
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("total", recent.size());
        map.put("statusCount", recent.stream().collect(Collectors.groupingBy(
                t -> t.getStatus() == null ? "UNKNOWN" : t.getStatus(), Collectors.counting())));
        map.put("degradeCount", recent.stream().filter(t -> t.getDegradeMode() != null && t.getDegradeMode() == 1).count());
        map.put("doneCount", recent.stream().filter(t -> "DONE".equals(t.getStatus())).count());
        map.put("avgHorizon", recent.isEmpty() ? 0 : recent.stream()
                .filter(t -> t.getHorizonHours() != null)
                .mapToInt(ForecastTask::getHorizonHours).average().orElse(0));
        return map;
    }

    private List<ForecastSeries> seriesOf(Long taskId) {
        return seriesMapper.selectList(new LambdaQueryWrapper<ForecastSeries>()
                .eq(ForecastSeries::getTaskId, taskId)
                .orderByAsc(ForecastSeries::getForecastTime));
    }

    private List<StressPrecheck> prechecksOf(Long taskId) {
        return precheckMapper.selectList(new LambdaQueryWrapper<StressPrecheck>()
                .eq(StressPrecheck::getTaskId, taskId)
                .orderByAsc(StressPrecheck::getWindowStart));
    }

    private List<ForecastPlan> plansOf(Long taskId) {
        return planMapper.selectList(new LambdaQueryWrapper<ForecastPlan>()
                .eq(ForecastPlan::getTaskId, taskId)
                .orderByAsc(ForecastPlan::getId));
    }
}
