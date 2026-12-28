package com.agri.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("t_user")
public class User {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    @JsonIgnore
    private String password;

    /** 昵称（三方登录自动填充，缺省取 realName） */
    private String nickname;

    /** 头像地址（三方授权回填） */
    private String avatar;

    /** 真实姓名 */
    private String realName;

    private String phone;

    /** 1-农户 2-管理员；未登录游客不落库 */
    private Integer role;

    /** 1-正常 0-禁用 */
    private Integer status;

    /** 所属农场名称 */
    private String farmName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;
}
