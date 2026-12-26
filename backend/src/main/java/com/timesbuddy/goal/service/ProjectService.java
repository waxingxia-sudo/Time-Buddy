package com.timesbuddy.goal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.timesbuddy.common.BusinessException;
import com.timesbuddy.common.ResultCode;
import com.timesbuddy.goal.entity.Project;
import com.timesbuddy.goal.mapper.GoalMapper;
import com.timesbuddy.goal.mapper.ProjectMapper;
import com.timesbuddy.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectMapper projectMapper;
    private final GoalMapper goalMapper;

    public List<Project> list() {
        return projectMapper.selectList(new LambdaQueryWrapper<Project>()
                .eq(Project::getUserId, UserContext.get())
                .orderByDesc(Project::getId));
    }

    public Project getOwned(Long id) {
        Project project = projectMapper.selectById(id);
        if (project == null || !project.getUserId().equals(UserContext.get())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "项目不存在");
        }
        return project;
    }

    public Project create(Project project) {
        project.setId(null);
        project.setUserId(UserContext.get());
        if (project.getGoalId() != null) {
            checkGoalOwned(project.getGoalId());
        }
        if (project.getStatus() == null) {
            project.setStatus("IN_PROGRESS");
        }
        if (project.getProgress() == null) {
            project.setProgress(0);
        }
        projectMapper.insert(project);
        return project;
    }

    public Project update(Long id, Project patch) {
        Project project = getOwned(id);
        if (patch.getName() != null) {
            project.setName(patch.getName());
        }
        if (patch.getDescription() != null) {
            project.setDescription(patch.getDescription());
        }
        if (patch.getGoalId() != null) {
            checkGoalOwned(patch.getGoalId());
            project.setGoalId(patch.getGoalId());
        }
        if (patch.getStartDate() != null) {
            project.setStartDate(patch.getStartDate());
        }
        if (patch.getEndDate() != null) {
            project.setEndDate(patch.getEndDate());
        }
        if (patch.getStatus() != null && List.of("IN_PROGRESS", "COMPLETED", "PAUSED", "CANCELLED").contains(patch.getStatus())) {
            project.setStatus(patch.getStatus());
        }
        if (patch.getProgress() != null) {
            project.setProgress(Math.max(0, Math.min(100, patch.getProgress())));
        }
        projectMapper.updateById(project);
        return project;
    }

    public void delete(Long id) {
        getOwned(id);
        projectMapper.deleteById(id);
    }

    private void checkGoalOwned(Long goalId) {
        if (goalMapper.selectById(goalId) == null) {
            throw new BusinessException("关联的目标不存在");
        }
    }
}
