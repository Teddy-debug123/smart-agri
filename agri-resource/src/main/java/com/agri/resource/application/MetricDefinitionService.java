package com.agri.resource.application;

import cn.hutool.core.util.StrUtil;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.dto.MetricDefinitionDTO;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.MetricDefinition;
import com.agri.resource.infrastructure.persistence.mapper.MetricDefinitionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 指标元数据服务：统一指标口径解析（编码/中文名）与有效范围校验
 */
@Service
public class MetricDefinitionService {

    private final MetricDefinitionMapper mapper;

    public MetricDefinitionService(MetricDefinitionMapper mapper) {
        this.mapper = mapper;
    }

    public List<MetricDefinitionDTO> listAll() {
        return mapper.selectList(new LambdaQueryWrapper<MetricDefinition>()
                        .eq(MetricDefinition::getEnabled, 1)
                        .orderByAsc(MetricDefinition::getId))
                .stream().map(ResourceAssembler::toMetricDefinitionDTO).collect(Collectors.toList());
    }

    /**
     * 按编码或中文名解析指标定义
     */
    public MetricDefinition resolve(String codeOrName) {
        if (StrUtil.isBlank(codeOrName)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "指标不能为空");
        }
        MetricDefinition definition = mapper.selectOne(new LambdaQueryWrapper<MetricDefinition>()
                .eq(MetricDefinition::getEnabled, 1)
                .and(w -> w.eq(MetricDefinition::getMetricCode, codeOrName.trim())
                        .or().eq(MetricDefinition::getMetricName, codeOrName.trim()))
                .last("limit 1"));
        if (definition == null) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "未定义的指标：" + codeOrName);
        }
        return definition;
    }
}
