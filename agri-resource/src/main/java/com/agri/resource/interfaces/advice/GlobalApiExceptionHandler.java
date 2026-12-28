package com.agri.resource.interfaces.advice;

import com.agri.common.exception.BizException;
import com.agri.contracts.common.ApiResponse;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import javax.validation.ConstraintViolationException;
import java.util.stream.Collectors;

/**
 * 统一异常处理：优先于 agri-common 默认异常处理，保证新服务错误码/链路ID统一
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

    @ExceptionHandler(BizException.class)
    public ApiResponse<Void> handleBiz(BizException e) {
        log.warn("业务异常：{}", e.getMessage());
        return withTrace(ApiResponse.fail(ErrorCode.BAD_REQUEST, e.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ApiResponse<Void> handleValid(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return withTrace(ApiResponse.fail(ErrorCode.VALIDATION_FAILED, msg));
    }

    @ExceptionHandler(BindException.class)
    public ApiResponse<Void> handleBind(BindException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return withTrace(ApiResponse.fail(ErrorCode.VALIDATION_FAILED, msg));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ApiResponse<Void> handleConstraint(ConstraintViolationException e) {
        return withTrace(ApiResponse.fail(ErrorCode.VALIDATION_FAILED, e.getMessage()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public ApiResponse<Void> handleBadRequest(Exception e) {
        return withTrace(ApiResponse.fail(ErrorCode.BAD_REQUEST, "请求参数格式错误: " + e.getMessage()));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ApiResponse<Void> handleDuplicate(DuplicateKeyException e) {
        log.warn("唯一约束冲突：{}", e.getMessage());
        return withTrace(ApiResponse.fail(ErrorCode.CONFLICT, "数据已存在，请勿重复提交"));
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
