package com.agri.user.controller;

import com.agri.common.result.R;
import com.agri.common.util.JwtUtil;
import com.agri.contracts.common.ErrorCode;
import com.agri.contracts.exception.ApiException;
import com.agri.user.service.AuthService;
import com.agri.user.service.OAuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * QQ / 微信 OAuth2.0 授权登录、绑定与解绑
 * 回调接口独立隔离：GET 供浏览器重定向回调（返回 postMessage 页面），POST 供前端直接交换
 */
@RestController
@RequestMapping("/users/oauth")
public class OAuthController {

    private final OAuthService oauthService;
    private final AuthService authService;
    private final ObjectMapper objectMapper;

    public OAuthController(OAuthService oauthService, AuthService authService, ObjectMapper objectMapper) {
        this.oauthService = oauthService;
        this.authService = authService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/providers")
    public R<Map<String, Object>> providers() {
        return R.ok(oauthService.providers());
    }

    @GetMapping("/bindings")
    public R<?> bindings(HttpServletRequest request) {
        return R.ok(authService.bindings(requireUserId(request)));
    }

    @GetMapping("/{provider}/authorize")
    public R<Map<String, Object>> authorize(@PathVariable("provider") String provider,
                                            @RequestParam(value = "bind", required = false) Boolean bind,
                                            HttpServletRequest request) {
        Long userId = bind != null && bind ? requireUserId(request) : null;
        return R.ok(oauthService.authorize(provider, userId));
    }

    /** 浏览器重定向回调：返回一个向父窗口 / 打开者 postMessage 的极简页面 */
    @GetMapping(value = "/{provider}/callback", produces = MediaType.TEXT_HTML_VALUE)
    public String callbackPage(@PathVariable("provider") String provider,
                               @RequestParam(value = "code", required = false) String code,
                               @RequestParam(value = "state", required = false) String state) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "agri-oauth");
        payload.put("provider", provider.toUpperCase());
        try {
            Map<String, Object> result = oauthService.callback(provider, code, state);
            payload.put("ok", true);
            payload.put("result", result);
        } catch (Exception e) {
            payload.put("ok", false);
            payload.put("message", e.getMessage());
        }
        return page(payload);
    }

    /** 前端直接交换（微信扫码 iframe 场景也可用） */
    @PostMapping("/{provider}/callback")
    public R<Map<String, Object>> callback(@PathVariable("provider") String provider,
                                           @RequestBody Map<String, String> body) {
        return R.ok(oauthService.callback(provider, body.get("code"), body.get("state")));
    }

    @DeleteMapping("/{provider}")
    public R<Map<String, Object>> unbind(@PathVariable("provider") String provider, HttpServletRequest request) {
        return R.ok(oauthService.unbind(provider, requireUserId(request)));
    }

    private Long requireUserId(HttpServletRequest request) {
        String header = request.getHeader("X-User-Id");
        if (header != null && !header.isEmpty()) {
            try {
                return Long.valueOf(header);
            } catch (NumberFormatException ignore) {
                // fallthrough
            }
        }
        String auth = request.getHeader("Authorization");
        String token = auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null;
        Long userId = JwtUtil.parseUserId(token);
        if (userId == null) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
        return userId;
    }

    private String page(Map<String, Object> payload) {
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            json = "{\"type\":\"agri-oauth\",\"ok\":false}";
        }
        return "<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">"
                + "<title>授权结果</title><style>body{font-family:system-ui;background:#100904;color:#ffedd7;"
                + "display:flex;align-items:center;justify-content:center;height:100vh;margin:0}"
                + "div{text-align:center;font-size:14px;letter-spacing:.08em}</style></head><body><div>授权处理中…</div>"
                + "<script>(function(){var payload=" + json + ";"
                + "try{if(window.opener){window.opener.postMessage(payload,'*');}}catch(e){}"
                + "try{if(window.parent&&window.parent!==window){window.parent.postMessage(payload,'*');}}catch(e){}"
                + "document.querySelector('div').textContent=payload.ok?'授权成功，正在返回…':'授权失败，请返回重试';"
                + "setTimeout(function(){try{window.close();}catch(e){}},600);})();</script></body></html>";
    }
}
