package com.agri.suitability.application;

import com.agri.contracts.dto.CropProfileDTO;
import com.agri.suitability.application.assembler.AssessmentAssembler;
import com.agri.suitability.domain.model.CropSuitabilityProfile;
import com.agri.suitability.infrastructure.persistence.mapper.CropSuitabilityProfileMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 作物适宜性参数服务
 */
@Service
public class CropProfileService {

    private final CropSuitabilityProfileMapper mapper;
    private final AssessmentAssembler assembler;

    public CropProfileService(CropSuitabilityProfileMapper mapper, AssessmentAssembler assembler) {
        this.mapper = mapper;
        this.assembler = assembler;
    }

    public List<CropSuitabilityProfile> listEnabledEntities() {
        return mapper.selectList(new LambdaQueryWrapper<CropSuitabilityProfile>()
                .eq(CropSuitabilityProfile::getEnabled, 1)
                .orderByAsc(CropSuitabilityProfile::getId));
    }

    public List<CropProfileDTO> listDTOs() {
        return listEnabledEntities().stream().map(assembler::toCropDTO).collect(Collectors.toList());
    }
}
