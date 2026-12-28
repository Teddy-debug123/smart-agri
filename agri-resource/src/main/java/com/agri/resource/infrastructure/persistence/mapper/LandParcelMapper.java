package com.agri.resource.infrastructure.persistence.mapper;

import com.agri.resource.domain.model.LandParcel;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 地块台账 Mapper
 */
public interface LandParcelMapper extends BaseMapper<LandParcel> {

    @Insert("INSERT INTO t_land_parcel_archive (parcel_id, parcel_no, farm_id, user_id, name, area, address, crop_type, " +
            "farm_type, soil_type, irrigation_type, status, longitude, latitude, version, source, trace_id, " +
            "created_by, updated_by, create_time, update_time, archived_by) VALUES (" +
            "#{p.id}, #{p.parcelNo}, #{p.farmId}, #{p.userId}, #{p.name}, #{p.area}, #{p.address}, #{p.cropType}, " +
            "#{p.farmType}, #{p.soilType}, #{p.irrigationType}, #{p.status}, #{p.longitude}, #{p.latitude}, " +
            "#{p.version}, #{p.source}, #{p.traceId}, #{p.createdBy}, #{p.updatedBy}, #{p.createTime}, #{p.updateTime}, #{operator})")
    int archiveInsert(@Param("p") LandParcel parcel, @Param("operator") String operator);

    @Update("UPDATE t_land_parcel SET deleted = 1, version = version + 1, updated_by = #{updatedBy}, " +
            "trace_id = #{traceId}, update_time = NOW() WHERE id = #{id} AND version = #{expectedVersion} AND deleted = 0")
    int logicalDelete(@Param("id") Long id, @Param("expectedVersion") int expectedVersion,
                      @Param("updatedBy") String updatedBy, @Param("traceId") String traceId);
}
