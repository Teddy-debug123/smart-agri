package com.agri.resource.application.assembler;

import com.agri.contracts.dto.EnvMetricDTO;
import com.agri.contracts.dto.MetricDefinitionDTO;
import com.agri.contracts.dto.ParcelDTO;
import com.agri.contracts.dto.SoilProfileDTO;
import com.agri.contracts.dto.SuitabilityBindingDTO;
import com.agri.contracts.dto.WeatherObservationDTO;
import com.agri.resource.domain.model.EnvMetric;
import com.agri.resource.domain.model.LandParcel;
import com.agri.resource.domain.model.MetricDefinition;
import com.agri.resource.domain.model.ResourceSnapshot;
import com.agri.resource.domain.model.SoilProfile;
import com.agri.resource.domain.model.SuitabilityBinding;
import com.agri.resource.domain.model.WeatherObservation;
import com.agri.resource.interfaces.dto.LegacySensorDataDTO;
import com.agri.resource.interfaces.dto.SnapshotDTO;

/**
 * 领域对象 ↔ 契约 DTO 转换器
 */
public final class ResourceAssembler {

    private ResourceAssembler() {
    }

    public static ParcelDTO toParcelDTO(LandParcel p) {
        if (p == null) {
            return null;
        }
        ParcelDTO dto = new ParcelDTO();
        dto.setId(p.getId());
        dto.setParcelNo(p.getParcelNo());
        dto.setFarmId(p.getFarmId() == null ? p.getId() : p.getFarmId());
        dto.setUserId(p.getUserId());
        dto.setName(p.getName());
        dto.setArea(p.getArea());
        dto.setAddress(p.getAddress());
        dto.setCropType(p.getCropType());
        dto.setFarmType(p.getFarmType());
        dto.setSoilType(p.getSoilType());
        dto.setIrrigationType(p.getIrrigationType());
        dto.setStatus(p.getStatus());
        dto.setLongitude(p.getLongitude());
        dto.setLatitude(p.getLatitude());
        dto.setVersion(p.getVersion());
        dto.setSource(p.getSource());
        dto.setTraceId(p.getTraceId());
        dto.setCreatedBy(p.getCreatedBy());
        dto.setUpdatedBy(p.getUpdatedBy());
        dto.setCreateTime(p.getCreateTime());
        dto.setUpdateTime(p.getUpdateTime());
        return dto;
    }

    public static SoilProfileDTO toSoilDTO(SoilProfile s) {
        if (s == null) {
            return null;
        }
        SoilProfileDTO dto = new SoilProfileDTO();
        dto.setId(s.getId());
        dto.setParcelId(s.getParcelId());
        dto.setSoilType(s.getSoilType());
        dto.setPh(s.getPh());
        dto.setOrganicMatter(s.getOrganicMatter());
        dto.setNitrogen(s.getNitrogen());
        dto.setPhosphorus(s.getPhosphorus());
        dto.setPotassium(s.getPotassium());
        dto.setMoisture(s.getMoisture());
        dto.setSamplingDepth(s.getSamplingDepth());
        dto.setSamplingTime(s.getSamplingTime());
        dto.setVersion(s.getVersion());
        dto.setSource(s.getSource());
        dto.setTraceId(s.getTraceId());
        dto.setCreatedBy(s.getCreatedBy());
        dto.setUpdatedBy(s.getUpdatedBy());
        dto.setCreateTime(s.getCreateTime());
        dto.setUpdateTime(s.getUpdateTime());
        return dto;
    }

    public static WeatherObservationDTO toWeatherDTO(WeatherObservation w) {
        if (w == null) {
            return null;
        }
        WeatherObservationDTO dto = new WeatherObservationDTO();
        dto.setId(w.getId());
        dto.setParcelId(w.getParcelId());
        dto.setTemperature(w.getTemperature());
        dto.setHumidity(w.getHumidity());
        dto.setRainfall(w.getRainfall());
        dto.setLightIntensity(w.getLightIntensity());
        dto.setWindSpeed(w.getWindSpeed());
        dto.setCo2(w.getCo2());
        dto.setCollectTime(w.getCollectTime());
        dto.setVersion(w.getVersion());
        dto.setSource(w.getSource());
        dto.setTraceId(w.getTraceId());
        dto.setCreatedBy(w.getCreatedBy());
        dto.setCreateTime(w.getCreateTime());
        return dto;
    }

    public static EnvMetricDTO toEnvMetricDTO(EnvMetric m) {
        if (m == null) {
            return null;
        }
        EnvMetricDTO dto = new EnvMetricDTO();
        dto.setId(m.getId());
        dto.setParcelId(m.getParcelId());
        dto.setFarmId(m.getFarmId() == null ? m.getParcelId() : m.getFarmId());
        dto.setDeviceNo(m.getDeviceNo());
        dto.setMetricCode(m.getMetricCode());
        dto.setMetricName(m.getMetricName());
        dto.setValue(m.getValue());
        dto.setUnit(m.getUnit());
        dto.setCollectTime(m.getCollectTime());
        dto.setQuality(m.getQuality());
        dto.setVersion(m.getVersion());
        dto.setSource(m.getSource());
        dto.setTraceId(m.getTraceId());
        dto.setCreatedBy(m.getCreatedBy());
        dto.setCreateTime(m.getCreateTime());
        return dto;
    }

    public static LegacySensorDataDTO toLegacyDTO(EnvMetric m) {
        LegacySensorDataDTO dto = new LegacySensorDataDTO();
        dto.setId(m.getId());
        dto.setDeviceNo(m.getDeviceNo());
        dto.setFarmId(m.getParcelId());
        dto.setMetric(m.getMetricName());
        dto.setValue(m.getValue());
        dto.setUnit(m.getUnit());
        dto.setCollectTime(m.getCollectTime());
        return dto;
    }

    public static LegacySensorDataDTO toLegacyDTO(EnvMetricDTO m) {
        LegacySensorDataDTO dto = new LegacySensorDataDTO();
        dto.setId(m.getId());
        dto.setDeviceNo(m.getDeviceNo());
        dto.setFarmId(m.getParcelId());
        dto.setMetric(m.getMetricName());
        dto.setValue(m.getValue());
        dto.setUnit(m.getUnit());
        dto.setCollectTime(m.getCollectTime());
        return dto;
    }

    public static MetricDefinitionDTO toMetricDefinitionDTO(MetricDefinition d) {
        if (d == null) {
            return null;
        }
        MetricDefinitionDTO dto = new MetricDefinitionDTO();
        dto.setId(d.getId());
        dto.setMetricCode(d.getMetricCode());
        dto.setMetricName(d.getMetricName());
        dto.setUnit(d.getUnit());
        dto.setCategory(d.getCategory());
        dto.setValidMin(d.getValidMin());
        dto.setValidMax(d.getValidMax());
        dto.setOptimalMin(d.getOptimalMin());
        dto.setOptimalMax(d.getOptimalMax());
        dto.setDescription(d.getDescription());
        dto.setEnabled(d.getEnabled());
        return dto;
    }

    public static SuitabilityBindingDTO toBindingDTO(SuitabilityBinding b) {
        if (b == null) {
            return null;
        }
        SuitabilityBindingDTO dto = new SuitabilityBindingDTO();
        dto.setParcelId(b.getParcelId());
        dto.setAssessmentId(b.getAssessmentId());
        dto.setAssessmentNo(b.getAssessmentNo());
        dto.setCropName(b.getCropName());
        dto.setTotalScore(b.getTotalScore());
        dto.setGrade(b.getGrade());
        dto.setRiskLevel(b.getRiskLevel());
        dto.setRiskCount(b.getRiskCount());
        dto.setRecommendedCrop(b.getRecommendedCrop());
        dto.setZoneType(b.getZoneType());
        dto.setEvaluatedAt(b.getEvaluatedAt());
        dto.setAssessmentVersion(b.getAssessmentVersion());
        dto.setSource(b.getSource());
        return dto;
    }

    public static SnapshotDTO toSnapshotDTO(ResourceSnapshot s) {
        if (s == null) {
            return null;
        }
        SnapshotDTO dto = new SnapshotDTO();
        dto.setId(s.getId());
        dto.setSnapshotNo(s.getSnapshotNo());
        dto.setParcelId(s.getParcelId());
        dto.setVersion(s.getVersion());
        dto.setDataVersion(s.getDataVersion());
        dto.setChecksum(s.getChecksum());
        dto.setSource(s.getSource());
        dto.setTraceId(s.getTraceId());
        dto.setCreatedBy(s.getCreatedBy());
        dto.setCreateTime(s.getCreateTime());
        return dto;
    }
}
