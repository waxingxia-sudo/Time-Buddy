package com.timesbuddy.user.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.timesbuddy.common.BusinessException;
import com.timesbuddy.security.JwtUtil;
import com.timesbuddy.user.dto.LoginRequest;
import com.timesbuddy.user.dto.RegisterRequest;
import com.timesbuddy.user.entity.User;
import com.timesbuddy.user.entity.UserPreference;
import com.timesbuddy.user.mapper.UserMapper;
import com.timesbuddy.user.mapper.UserPreferenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final UserPreferenceMapper preferenceMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Transactional
    public Map<String, Object> register(RegisterRequest req) {
        Long exists = userMapper.selectCount(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, req.getUsername()));
        if (exists > 0) {
            throw new BusinessException("用户名已被占用");
        }
        User user = new User();
        user.setUsername(req.getUsername());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setNickname(req.getNickname() == null || req.getNickname().isBlank()
                ? req.getUsername() : req.getNickname());
        user.setEmail(req.getEmail());
        user.setStatus(1);
        userMapper.insert(user);

        // 注册时初始化默认偏好行
        UserPreference pref = new UserPreference();
        pref.setUserId(user.getId());
        pref.setDailyAvailableMinutes(240);
        pref.setPreferredStartTime(java.time.LocalTime.of(8, 0));
        pref.setPreferredEndTime(java.time.LocalTime.of(22, 0));
        pref.setRestDuration(10);
        pref.setPlanningStyle("BALANCED");
        preferenceMapper.insert(pref);

        return loginResponse(user);
    }

    public Map<String, Object> login(LoginRequest req) {
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getUsername, req.getUsername()));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new BusinessException("用户名或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException("账号已被禁用");
        }
        return loginResponse(user);
    }

    private Map<String, Object> loginResponse(User user) {
        Map<String, Object> data = new HashMap<>();
        data.put("token", jwtUtil.generate(user.getId(), user.getUsername()));
        data.put("user", user);
        return data;
    }
}
