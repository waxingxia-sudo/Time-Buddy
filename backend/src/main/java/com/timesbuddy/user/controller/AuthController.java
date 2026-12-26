package com.timesbuddy.user.controller;

import com.timesbuddy.common.Result;
import com.timesbuddy.user.dto.LoginRequest;
import com.timesbuddy.user.dto.RegisterRequest;
import com.timesbuddy.user.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public Result<Map<String, Object>> register(@Valid @RequestBody RegisterRequest req) {
        return Result.success(authService.register(req));
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        return Result.success(authService.login(req));
    }

    @PostMapping("/logout")
    public Result<Void> logout() {
        // JWT 无状态，登出由前端清除本地 token 即可
        return Result.success();
    }
}
