package com.timesbuddy.user.service;

import com.timesbuddy.common.BusinessException;
import com.timesbuddy.security.UserContext;
import com.timesbuddy.user.dto.UpdatePreferenceRequest;
import com.timesbuddy.user.entity.User;
import com.timesbuddy.user.entity.UserPreference;
import com.timesbuddy.user.mapper.UserMapper;
import com.timesbuddy.user.mapper.UserPreferenceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserService {

    private static final Set<String> STYLES = Set.of("BALANCED", "FOCUSED", "FLEXIBLE");

    private final UserMapper userMapper;
    private final UserPreferenceMapper preferenceMapper;

    public User getProfile() {
        return requireUser(UserContext.get());
    }

    public User updateProfile(User patch) {
        Long userId = UserContext.get();
        User user = requireUser(userId);
        if (patch.getNickname() != null) {
            user.setNickname(patch.getNickname());
        }
        if (patch.getEmail() != null) {
            user.setEmail(patch.getEmail());
        }
        if (patch.getAvatar() != null) {
            user.setAvatar(patch.getAvatar());
        }
        userMapper.updateById(user);
        return user;
    }

    public UserPreference getPreferences() {
        return requirePreference(UserContext.get());
    }

    public UserPreference updatePreferences(UpdatePreferenceRequest req) {
        Long userId = UserContext.get();
        UserPreference pref = requirePreference(userId);
        if (req.getDailyAvailableMinutes() != null) {
            pref.setDailyAvailableMinutes(req.getDailyAvailableMinutes());
        }
        if (req.getPreferredStartTime() != null) {
            pref.setPreferredStartTime(req.getPreferredStartTime());
        }
        if (req.getPreferredEndTime() != null) {
            pref.setPreferredEndTime(req.getPreferredEndTime());
        }
        if (pref.getPreferredEndTime() != null && pref.getPreferredStartTime() != null
                && !pref.getPreferredEndTime().isAfter(pref.getPreferredStartTime())) {
            throw new BusinessException("结束时间必须晚于开始时间");
        }
        if (req.getRestDuration() != null) {
            pref.setRestDuration(req.getRestDuration());
        }
        if (req.getPlanningStyle() != null) {
            if (!STYLES.contains(req.getPlanningStyle())) {
                throw new BusinessException("规划风格不合法");
            }
            pref.setPlanningStyle(req.getPlanningStyle());
        }
        preferenceMapper.updateById(pref);
        return pref;
    }

    private User requireUser(Long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        return user;
    }

    private UserPreference requirePreference(Long userId) {
        UserPreference pref = preferenceMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<UserPreference>()
                        .eq(UserPreference::getUserId, userId));
        if (pref == null) {
            throw new BusinessException("偏好配置缺失，请重新登录触发初始化");
        }
        return pref;
    }
}
