package com.agri.user.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.agri.common.exception.BizException;
import com.agri.common.util.JwtUtil;
import com.agri.user.entity.User;
import com.agri.user.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class UserService {

    @Autowired
    private UserMapper userMapper;

    public Map<String, Object> login(String username, String password) {
        if (username == null || password == null) {
            throw new BizException("用户名或密码不能为空");
        }
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (user == null) {
            throw new BizException("用户不存在");
        }
        if (!DigestUtil.md5Hex(password).equals(user.getPassword())) {
            throw new BizException("密码错误");
        }
        Map<String, Object> result = new HashMap<>();
        result.put("token", JwtUtil.create(user.getId(), user.getUsername()));
        result.put("user", user);
        return result;
    }

    public User register(User user) {
        Integer count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, user.getUsername()));
        if (count != null && count > 0) {
            throw new BizException("用户名已存在");
        }
        user.setId(null);
        user.setPassword(DigestUtil.md5Hex(user.getPassword() == null ? "123456" : user.getPassword()));
        if (user.getRole() == null) {
            user.setRole(1);
        }
        userMapper.insert(user);
        return user;
    }

    public User getById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        return user;
    }
}
