package com.agri.device.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_device")
public class Device {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 设备编号，全局唯一 */
    private String deviceNo;

    private String name;

    /** TEMP_HUMI / SOIL_MOIST / SOIL_PH / LIGHT / CO2 / IRRIGATION / FAN */
    private String type;

    private Long farmId;

    /** 0-离线 1-在线 */
    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime lastHeartbeat;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;
}
