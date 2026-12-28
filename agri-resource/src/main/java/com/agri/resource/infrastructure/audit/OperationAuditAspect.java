package com.agri.resource.infrastructure.audit;

import com.agri.common.util.UserContext;
import com.agri.resource.domain.model.OperationAudit;
import com.agri.resource.infrastructure.persistence.mapper.OperationAuditMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.Arrays;

/**
 * 操作审计切面：统一落库操作人、链路ID、耗时、入参摘要与结果
 */
@Slf4j
@Aspect
@Component
public class OperationAuditAspect {

    private final OperationAuditMapper auditMapper;
    private final ObjectMapper objectMapper;

    public OperationAuditAspect(OperationAuditMapper auditMapper, ObjectMapper objectMapper) {
        this.auditMapper = auditMapper;
        this.objectMapper = objectMapper;
    }

    @Around("@annotation(auditLog)")
    public Object around(ProceedingJoinPoint pjp, AuditLog auditLog) throws Throwable {
        long start = System.currentTimeMillis();
        String result = "SUCCESS";
        String errorMsg = null;
        try {
            return pjp.proceed();
        } catch (Throwable t) {
            result = "FAIL";
            errorMsg = truncate(t.getMessage(), 480);
            throw t;
        } finally {
            try {
                OperationAudit audit = new OperationAudit();
                audit.setModule(auditLog.module());
                audit.setAction(auditLog.action());
                audit.setOperator(currentOperator());
                audit.setTraceId(MDC.get("traceId"));
                audit.setRequestSummary(truncate(toJson(pjp.getArgs()), 1800));
                audit.setResult(result);
                audit.setErrorMsg(errorMsg);
                audit.setCostMs(System.currentTimeMillis() - start);
                audit.setClientIp(currentIp());
                audit.setCreateTime(LocalDateTime.now());
                auditMapper.insert(audit);
            } catch (Exception e) {
                // 审计失败不影响主链路
                log.warn("操作审计落库失败: {}", e.getMessage());
            }
        }
    }

    private String currentOperator() {
        String username = UserContext.getUsername();
        return username == null ? "system" : username;
    }

    private String currentIp() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return null;
            }
            HttpServletRequest request = attrs.getRequest();
            String forwarded = request.getHeader("X-Forwarded-For");
            return forwarded != null ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
        } catch (Exception e) {
            return null;
        }
    }

    private String toJson(Object[] args) {
        try {
            return objectMapper.writeValueAsString(args == null ? new Object[0] : Arrays.asList(args));
        } catch (Exception e) {
            return Arrays.toString(args);
        }
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
