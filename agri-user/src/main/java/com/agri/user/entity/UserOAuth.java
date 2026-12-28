package com.agri.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 第三方账号绑定：一个主账号可绑定多个 QQ / 微信账号
 */
@Data
@TableName("t_user_oauth")
public class UserOAuth {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** QQ / WECHAT */
    private String provider;

    private String openId;

    private String unionId;

    private String nickname;

    private String avatar;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime bindTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;
}
