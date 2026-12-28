package com.agri.contracts.common;

/**
 * 全域统一错误码：2xxxx/4xxxx/5xxxx 分段，业务码可按模块扩展
 */
public enum ErrorCode {

    SUCCESS(200, "ok"),

    BAD_REQUEST(40000, "请求参数错误"),
    VALIDATION_FAILED(40001, "数据校验失败"),
    DATA_OUT_OF_RANGE(40002, "数据超出有效范围"),
    UNAUTHORIZED(40100, "未登录或登录已过期"),
    INVALID_TOKEN(40101, "登录令牌无效"),
    TOKEN_EXPIRED(40102, "登录令牌已过期"),
    FORBIDDEN(40300, "当前角色无权执行该操作"),
    NOT_FOUND(40400, "资源不存在"),
    CONFLICT(40900, "数据版本冲突"),
    DUPLICATE_EVENT(40901, "重复事件"),
    RATE_LIMITED(42900, "请求过于频繁，请稍后重试"),

    INTERNAL_ERROR(50000, "系统内部错误"),
    EVENT_PUBLISH_FAILED(50001, "领域事件投递失败"),
    ASSESSMENT_FAILED(50002, "适宜性评估失败"),
    DEPENDENCY_DEGRADED(50300, "依赖服务暂不可用，已执行降级策略");

    private final int code;
    private final String msg;

    ErrorCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public int getCode() {
        return code;
    }

    public String getMsg() {
        return msg;
    }
}
