package com.agri.resource.application;

import cn.hutool.core.util.StrUtil;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.dto.SuitabilityBindingDTO;
import com.agri.contracts.exception.ApiException;
import com.agri.resource.application.assembler.ResourceAssembler;
import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.model.SuitabilityBinding;
import com.agri.resource.domain.repository.LandParcelRepository;
import com.agri.resource.domain.repository.SuitabilityBindingRepository;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 适宜性评估结果绑定服务：接收 Feign 回写与 MQ 事件回写，按评估时间/编号幂等去重
 */
@Slf4j
@Service
public class SuitabilityBindingService {

    private final SuitabilityBindingRepository bindingRepository;
    private final LandParcelRepository parcelRepository;

    public SuitabilityBindingService(SuitabilityBindingRepository bindingRepository,
                                     LandParcelRepository parcelRepository) {
        this.bindingRepository = bindingRepository;
        this.parcelRepository = parcelRepository;
    }

    @Transactional(rollbackFor = Exception.class)
    public SuitabilityBindingDTO upsertBinding(SuitabilityBindingDTO dto, String source, String traceId) {
        if (dto == null || dto.getParcelId() == null) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "绑定缺少地块ID");
        }
        LandParcel parcel = parcelRepository.findById(dto.getParcelId());
        if (parcel == null) {
            throw new ApiException(ErrorCode.NOT_FOUND, "地块不存在：" + dto.getParcelId());
        }
        String operator = StrUtil.blankToDefault(traceId, "agri-suitability");
        String finalTraceId = StrUtil.blankToDefault(traceId, MDC.get("traceId"));
        SuitabilityBinding existing = bindingRepository.findByParcelId(dto.getParcelId());
        LocalDateTime now = LocalDateTime.now();
        if (existing == null) {
            SuitabilityBinding binding = new SuitabilityBinding();
            binding.setParcelId(dto.getParcelId());
            copyFields(dto, binding);
            binding.setSource(source);
            binding.setTraceId(finalTraceId);
            binding.setCreatedBy("agri-suitability");
            binding.setUpdatedBy("agri-suitability");
            binding.setCreateTime(now);
            binding.setUpdateTime(now);
            bindingRepository.insert(binding);
            log.info("评估结果绑定已创建 parcelId={}, assessmentNo={}, source={}", dto.getParcelId(), dto.getAssessmentNo(), source);
            return ResourceAssembler.toBindingDTO(binding);
        }
        // 乱序事件保护：旧评估结果不覆盖新结果；同一评估编号重复投递直接幂等返回
        if (Objects.equals(existing.getAssessmentNo(), dto.getAssessmentNo())) {
            log.info("评估结果绑定已存在，幂等忽略 parcelId={}, assessmentNo={}", dto.getParcelId(), dto.getAssessmentNo());
            return ResourceAssembler.toBindingDTO(existing);
        }
        if (existing.getEvaluatedAt() != null && dto.getEvaluatedAt() != null
                && dto.getEvaluatedAt().isBefore(existing.getEvaluatedAt())) {
            log.warn("忽略过期评估结果 parcelId={}, incoming={}, existing={}",
                    dto.getParcelId(), dto.getAssessmentNo(), existing.getAssessmentNo());
            return ResourceAssembler.toBindingDTO(existing);
        }
        copyFields(dto, existing);
        existing.setSource(source);
        existing.setTraceId(finalTraceId);
        existing.setUpdatedBy("agri-suitability");
        existing.setUpdateTime(now);
        bindingRepository.updateById(existing);
        log.info("评估结果绑定已更新 parcelId={}, assessmentNo={}, source={}", dto.getParcelId(), dto.getAssessmentNo(), source);
        return ResourceAssembler.toBindingDTO(existing);
    }

    public SuitabilityBindingDTO getByParcel(Long parcelId) {
        return ResourceAssembler.toBindingDTO(bindingRepository.findByParcelId(parcelId));
    }

    private void copyFields(SuitabilityBindingDTO dto, SuitabilityBinding binding) {
        binding.setAssessmentId(dto.getAssessmentId());
        binding.setAssessmentNo(dto.getAssessmentNo());
        binding.setCropName(dto.getCropName());
        binding.setTotalScore(dto.getTotalScore());
        binding.setGrade(dto.getGrade());
        binding.setRiskLevel(dto.getRiskLevel());
        binding.setRiskCount(dto.getRiskCount() == null ? 0 : dto.getRiskCount());
        binding.setRecommendedCrop(dto.getRecommendedCrop());
        binding.setZoneType(dto.getZoneType());
        binding.setEvaluatedAt(dto.getEvaluatedAt());
        binding.setAssessmentVersion(dto.getAssessmentVersion());
    }
}
