package com.agri.meteo.interfaces.advice;

import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 统一异常处理：输出统一错误码 + 链路ID
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class GlobalApiExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ApiResponse<Void> handleApi(ApiException e) {
        log.warn("业务异常 code={}, msg={}", e.getCode(), e.getMessage());
        return withTrace(ApiResponse.fail(e.getCode(), e.getMessage()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public ApiResponse<Void> handleBadRequest(Exception e) {
        return withTrace(ApiResponse.fail(ErrorCode.BAD_REQUEST, "请求参数格式错误: " + e.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return withTrace(ApiResponse.fail(ErrorCode.INTERNAL_ERROR, "服务异常：" + e.getMessage()));
    }

    private <T> ApiResponse<T> withTrace(ApiResponse<T> resp) {
        resp.setTraceId(MDC.get("traceId"));
        return resp;
    }
}