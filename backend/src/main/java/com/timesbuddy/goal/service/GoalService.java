package com.timesbuddy.goal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.timesbuddy.common.BusinessException;
import com.timesbuddy.common.ResultCode;
import com.timesbuddy.goal.entity.Goal;
import com.timesbuddy.goal.entity.GrowthRecord;
import com.timesbuddy.goal.mapper.GoalMapper;
import com.timesbuddy.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GoalService {

    private final GoalMapper goalMapper;
    private final GrowthService growthService;

    public List<Goal> list() {
        return goalMapper.selectList(new LambdaQueryWrapper<Goal>()
                .eq(Goal::getUserId, UserContext.get())
                .orderByDesc(Goal::getId));
    }

    public Goal getOwned(Long id) {
        Goal goal = goalMapper.selectById(id);
        if (goal == null || !goal.getUserId().equals(UserContext.get())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "目标不存在");
        }
        return goal;
    }

    public Goal create(Goal goal) {
        goal.setId(null);
        goal.setUserId(UserContext.get());
        if (goal.getGoalType() == null || goal.getGoalType().isBlank()) {
            goal.setGoalType("PERSONAL");
        }
        if (goal.getStatus() == null) {
            goal.setStatus("IN_PROGRESS");
        }
        if (goal.getProgress() == null) {
            goal.setProgress(0);
        }
        goalMapper.insert(goal);
        return goal;
    }

    public Goal update(Long id, Goal patch) {
        Goal goal = getOwned(id);
        if (patch.getTitle() != null) {
            goal.setTitle(patch.getTitle());
        }
        if (patch.getDescription() != null) {
            goal.setDescription(patch.getDescription());
        }
        if (patch.getGoalType() != null) {
            goal.setGoalType(patch.getGoalType());
        }
        if (patch.getStartDate() != null) {
            goal.setStartDate(patch.getStartDate());
        }
        if (patch.getTargetDate() != null) {
            goal.setTargetDate(patch.getTargetDate());
        }
        if (patch.getProgress() != null) {
            goal.setProgress(Math.max(0, Math.min(100, patch.getProgress())));
        }
        if (patch.getStatus() != null && List.of("IN_PROGRESS", "COMPLETED", "PAUSED", "CANCELLED").contains(patch.getStatus())) {
            goal.setStatus(patch.getStatus());
        }
        goalMapper.updateById(goal);
        return goal;
    }

    @Transactional
    public Goal complete(Long id) {
        Goal goal = getOwned(id);
        goal.setStatus("COMPLETED");
        goal.setProgress(100);
        goalMapper.updateById(goal);
        growthService.addForCurrentUser(GrowthRecord.TYPE_GOAL_DONE, goal.getId(),
                GrowthRecord.POINTS_GOAL_DONE, "达成目标「" + goal.getTitle() + "」");
        return goal;
    }

    public void delete(Long id) {
        getOwned(id);
        goalMapper.deleteById(id);
    }
}
