package com.timesbuddy.task.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.timesbuddy.common.BusinessException;
import com.timesbuddy.common.ResultCode;
import com.timesbuddy.security.UserContext;
import com.timesbuddy.task.dto.ScheduleRequest;
import com.timesbuddy.task.entity.Schedule;
import com.timesbuddy.task.mapper.ScheduleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ScheduleService {

    private static final Set<String> STATUSES = Set.of("PLANNED", "DONE", "MISSED", "CANCELLED");

    private final ScheduleMapper scheduleMapper;

    public List<Schedule> range(Long userId, LocalDate from, LocalDate to) {
        return scheduleMapper.selectList(new LambdaQueryWrapper<Schedule>()
                .eq(Schedule::getUserId, userId)
                .ge(Schedule::getScheduleDate, from)
                .le(Schedule::getScheduleDate, to)
                .in(Schedule::getStatus, "PLANNED", "DONE")
                .orderByAsc(Schedule::getStartTime));
    }

    public List<Schedule> myRange(LocalDate from, LocalDate to) {
        return range(UserContext.get(), from, to);
    }

    /** 与已有有效日程时间重叠的日程列表（供冲突检测工具与创建校验复用） */
    public List<Schedule> conflictsOf(Long userId, LocalDateTime start, LocalDateTime end, Long excludeId) {
        return scheduleMapper.selectList(new LambdaQueryWrapper<Schedule>()
                .eq(Schedule::getUserId, userId)
                .in(Schedule::getStatus, "PLANNED", "DONE")
                .lt(Schedule::getStartTime, end)
                .gt(Schedule::getEndTime, start)
                .ne(excludeId != null, Schedule::getId, excludeId));
    }

    public Schedule getOwned(Long id) {
        Schedule s = scheduleMapper.selectById(id);
        if (s == null || !s.getUserId().equals(UserContext.get())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "日程不存在");
        }
        return s;
    }

    public Schedule create(ScheduleRequest req) {
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new BusinessException("结束时间必须晚于开始时间");
        }
        Long userId = UserContext.get();
        List<Schedule> conflicts = conflictsOf(userId, req.getStartTime(), req.getEndTime(), null);
        if (!conflicts.isEmpty()) {
            throw new BusinessException("时间冲突：" + joinTitles(conflicts));
        }
        Schedule s = new Schedule();
        s.setUserId(userId);
        s.setTaskId(req.getTaskId());
        s.setTitle(req.getTitle());
        s.setStartTime(req.getStartTime());
        s.setEndTime(req.getEndTime());
        s.setScheduleDate(req.getStartTime().toLocalDate());
        s.setStatus("PLANNED");
        s.setSource(Schedule.SOURCE_MANUAL);
        scheduleMapper.insert(s);
        return s;
    }

    /** 规划方案确认时写入 AI 日程（冲突则整批回滚） */
    public Schedule createFromPlan(Long userId, Long taskId, String title,
                                   LocalDateTime start, LocalDateTime end) {
        List<Schedule> conflicts = conflictsOf(userId, start, end, null);
        if (!conflicts.isEmpty()) {
            throw new BusinessException("与已有日程冲突：" + joinTitles(conflicts));
        }
        Schedule s = new Schedule();
        s.setUserId(userId);
        s.setTaskId(taskId);
        s.setTitle(title);
        s.setStartTime(start);
        s.setEndTime(end);
        s.setScheduleDate(start.toLocalDate());
        s.setStatus("PLANNED");
        s.setSource(Schedule.SOURCE_AI_PLAN);
        scheduleMapper.insert(s);
        return s;
    }

    public Schedule update(Long id, ScheduleRequest req) {
        Schedule s = getOwned(id);
        if (req.getTitle() != null) {
            s.setTitle(req.getTitle());
        }
        if (req.getTaskId() != null) {
            s.setTaskId(req.getTaskId());
        }
        if (req.getStartTime() != null && req.getEndTime() != null) {
            if (!req.getEndTime().isAfter(req.getStartTime())) {
                throw new BusinessException("结束时间必须晚于开始时间");
            }
            List<Schedule> conflicts = conflictsOf(s.getUserId(), req.getStartTime(), req.getEndTime(), id);
            if (!conflicts.isEmpty()) {
                throw new BusinessException("时间冲突：" + joinTitles(conflicts));
            }
            s.setStartTime(req.getStartTime());
            s.setEndTime(req.getEndTime());
            s.setScheduleDate(req.getStartTime().toLocalDate());
        }
        scheduleMapper.updateById(s);
        return s;
    }

    public Schedule updateStatus(Long id, String status) {
        Schedule s = getOwned(id);
        if (!STATUSES.contains(status)) {
            throw new BusinessException("日程状态不合法");
        }
        s.setStatus(status);
        scheduleMapper.updateById(s);
        return s;
    }

    public void delete(Long id) {
        getOwned(id);
        scheduleMapper.deleteById(id);
    }

    private String joinTitles(List<Schedule> list) {
        return list.stream().map(Schedule::getTitle).limit(3).collect(Collectors.joining("、"));
    }
}
