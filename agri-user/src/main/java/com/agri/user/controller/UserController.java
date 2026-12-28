package com.agri.user.controller;

import com.agri.common.result.R;
import com.agri.common.util.JwtUtil;
import com.agri.user.entity.User;
import com.agri.user.mapper.UserMapper;
import com.agri.user.service.AuthService;
import com.agri.user.service.UserService;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;
    private final AuthService authService;
    private final UserMapper userMapper;

    public UserController(UserService userService, AuthService authService, UserMapper userMapper) {
        this.userService = userService;
        this.authService = authService;
        this.userMapper = userMapper;
    }

    @GetMapping("/{id}")
    public R<User> getById(@PathVariable("id") Long id) {
        return R.ok(userService.getById(id));
    }

    @GetMapping("/list")
    public R<List<User>> list() {
        return R.ok(userMapper.selectList(null));
    }

    @GetMapping("/current")
    public R<Map<String, Object>> current(HttpServletRequest request) {
        Long userId = JwtUtil.parseUserId(bearer(request));
        if (userId == null) {
            return R.fail("未登录");
        }
        return R.ok(authService.profile(userId));
    }

    private String bearer(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        return auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null;
    }
}
