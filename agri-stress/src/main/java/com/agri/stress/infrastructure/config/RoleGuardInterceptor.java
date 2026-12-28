package com.agri.stress.infrastructure.config;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 写接口角色校验：游客只读；诊断、处方下发要求农户或管理员
 * 网关已做统一拦截，这里作为直连端口的第二道防线
 */
public class RoleGuardInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("GET".equalsIgnoreCase(request.getMethod()) || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        // 内部预胁迫推演由 agri-env-forecast 服务调用，不校验终端用户角色
        if (path.startsWith("/api/v1/stress/predict")) {
            return true;
        }
        String role = request.getHeader("X-User-Role");
        if (role == null || role.isEmpty()) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "游客仅可查看数据，请登录后执行诊断或下发");
        }
        try {
            int r = Integer.parseInt(role);
            if (r != 1 && r != 2) {
                throw new ApiException(ErrorCode.FORBIDDEN, "当前角色无权执行该操作");
            }
        } catch (NumberFormatException e) {
            throw new ApiException(ErrorCode.FORBIDDEN, "角色信息无效");
        }
        return true;
    }
}
