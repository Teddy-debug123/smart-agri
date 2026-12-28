package com.agri.contracts.exception;

import com.agri.contracts.common.ErrorCode;
import lombok.Getter;

/**
 * 统一业务异常：携带标准错误码
 */
@Getter
public class ApiException extends RuntimeException {

    private final int code;

    public ApiException(ErrorCode errorCode) {
        super(errorCode.getMsg());
        this.code = errorCode.getCode();
    }

    public ApiException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }

    public ApiException(int code, String message) {
        super(message);
        this.code = code;
    }
}
