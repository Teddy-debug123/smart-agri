package com.agri.user.controller;

import com.agri.common.result.R;
import com.agri.common.util.JwtUtil;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import com.agri.user.interfaces.dto.ChangePasswordRequest;
import com.agri.user.interfaces.dto.LoginRequest;
import com.agri.user.interfaces.dto.RegisterRequest;
import com.agri.user.interfaces.dto.ResetPasswordRequest;
import com.agri.user.service.AuthService;
import com.agri.user.service.TokenService;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.Map;

/**
 * 账号体系接口：注册 / 登录 / 刷新 / 单点退出 / 个人资料 / 密码找回
 */
@RestController
@RequestMapping("/users")
public class AuthController {

    private final AuthService authService;
    private final TokenService tokenService;

    public AuthController(AuthService authService, TokenService tokenService) {
        this.authService = authService;
        this.tokenService = tokenService;
    }

    @PostMapping("/register")
    public R<Map<String, Object>> register(@Valid @RequestBody RegisterRequest req) {
        return R.ok(authService.register(req));
    }

    @PostMapping("/login")
    public R<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        return R.ok(authService.login(req));
    }

    @PostMapping("/refresh")
    public R<Map<String, Object>> refresh(@RequestBody Map<String, String> body) {
        return R.ok(tokenService.refresh(body.get("refreshToken")));
    }

    @PostMapping("/logout")
    public R<Map<String, Object>> logout(HttpServletRequest request) {
        Long userId = currentUserId(request);
        String auth = request.getHeader("Authorization");
        String token = auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null;
        Map<String, Object> claims = JwtUtil.verify(token);
        String jti = claims == null ? null : String.valueOf(claims.get("jti"));
        authService.logout(userId, jti, request.getHeader("X-Refresh-Token"));
        return R.ok(Map.of("success", true));
    }

    @GetMapping("/me")
    public R<Map<String, Object>> me(HttpServletRequest request) {
        return R.ok(authService.profile(requireUserId(request)));
    }

    @PutMapping("/password")
    public R<Map<String, Object>> changePassword(HttpServletRequest request,
                                                 @Valid @RequestBody ChangePasswordRequest req) {
        return R.ok(authService.changePassword(requireUserId(request), req));
    }

    @PostMapping("/password/reset-code")
    public R<Map<String, Object>> requestResetCode(@RequestBody Map<String, String> body) {
        return R.ok(authService.requestResetCode(body.get("username")));
    }

    @PostMapping("/password/reset")
    public R<Map<String, Object>> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        return R.ok(authService.resetPassword(req));
    }

    private Long requireUserId(HttpServletRequest request) {
        Long userId = currentUserId(request);
        if (userId == null) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        return userId;
    }

    private Long currentUserId(HttpServletRequest request) {
        String header = request.getHeader("X-User-Id");
        if (header != null && !header.isEmpty()) {
            try {
                return Long.valueOf(header);
            } catch (NumberFormatException ignore) {
                // 落到令牌解析
            }
        }
        String auth = request.getHeader("Authorization");
        String token = auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null;
        return JwtUtil.parseUserId(token);
    }
}
