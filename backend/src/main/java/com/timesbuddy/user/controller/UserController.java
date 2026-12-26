package com.timesbuddy.user.controller;

import com.timesbuddy.common.Result;
import com.timesbuddy.user.dto.UpdatePreferenceRequest;
import com.timesbuddy.user.entity.User;
import com.timesbuddy.user.entity.UserPreference;
import com.timesbuddy.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/profile")
    public Result<User> profile() {
        return Result.success(userService.getProfile());
    }

    @PutMapping("/profile")
    public Result<User> updateProfile(@RequestBody User patch) {
        return Result.success(userService.updateProfile(patch));
    }

    @GetMapping("/preferences")
    public Result<UserPreference> preferences() {
        return Result.success(userService.getPreferences());
    }

    @PutMapping("/preferences")
    public Result<UserPreference> updatePreferences(@Valid @RequestBody UpdatePreferenceRequest req) {
        return Result.success(userService.updatePreferences(req));
    }
}
