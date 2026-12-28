package com.agri.user.controller;

import com.agri.common.result.R;
import com.agri.common.util.UserContext;
import com.agri.user.entity.User;
import com.agri.user.mapper.UserMapper;
import com.agri.user.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/users")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private UserMapper userMapper;

    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        return R.ok(userService.login(body.get("username"), body.get("password")));
    }

    @PostMapping("/register")
    public R<User> register(@RequestBody User user) {
        return R.ok(userService.register(user));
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
    public R<User> current() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            return R.fail("未登录");
        }
        return R.ok(userService.getById(userId));
    }
}
