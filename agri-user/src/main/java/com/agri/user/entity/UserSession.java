package com.agri.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 刷新令牌会话：支持令牌轮换与单点退出
 */
@Data
@TableName("t_user_session")
public class UserSession {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String accessJti;

    private String refreshJti;

    private LocalDateTime expiresAt;

    /** 0-有效 1-已撤销 */
    private Integer revoked;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
