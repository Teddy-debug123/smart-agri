package com.agri.forecast.infrastructure.config;

import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 写接口角色校验：游客只读；生成推演、预案下发要求农户或管理员
 */
public class RoleGuardInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("GET".equalsIgnoreCase(request.getMethod()) || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String role = request.getHeader("X-User-Role");
        if (role == null || role.isEmpty()) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "游客仅可查看数据，请登录后生成推演或下发预案");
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
