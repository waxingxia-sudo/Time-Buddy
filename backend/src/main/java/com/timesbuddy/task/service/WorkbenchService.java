package com.timesbuddy.task.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.timesbuddy.security.UserContext;
import com.timesbuddy.task.entity.Schedule;
import com.timesbuddy.task.entity.Task;
import com.timesbuddy.task.mapper.ScheduleMapper;
import com.timesbuddy.task.mapper.TaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkbenchService {

    private final TaskMapper taskMapper;
    private final ScheduleMapper scheduleMapper;
    private final RiskCalculator riskCalculator;

    public Map<String, Object> today() {
        Long userId = UserContext.get();
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        List<Schedule> todaySchedules = scheduleMapper.selectList(new LambdaQueryWrapper<Schedule>()
                .eq(Schedule::getUserId, userId)
                .eq(Schedule::getScheduleDate, today)
                .in(Schedule::getStatus, "PLANNED", "DONE")
                .orderByAsc(Schedule::getStartTime));

        List<Task> dueToday = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getUserId, userId)
                .in(Task::getStatus, Task.STATUS_TODO, Task.STATUS_IN_PROGRESS)
                .ge(Task::getDeadline, today.atStartOfDay())
                .le(Task::getDeadline, today.atTime(23, 59, 59))
                .orderByAsc(Task::getDeadline));

        List<Task> upcomingDdl = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getUserId, userId)
                .in(Task::getStatus, Task.STATUS_TODO, Task.STATUS_IN_PROGRESS)
                .gt(Task::getDeadline, today.atTime(23, 59, 59))
                .le(Task::getDeadline, now.plusDays(7))
                .orderByAsc(Task::getDeadline)
                .last("LIMIT 10"));

        List<Task> active = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getUserId, userId)
                .in(Task::getStatus, Task.STATUS_TODO, Task.STATUS_IN_PROGRESS));
        active.forEach(t -> t.setRiskScore(
                java.math.BigDecimal.valueOf(riskCalculator.calculate(t, now))));
        List<Task> highRisk = active.stream()
                .filter(t -> t.getRiskScore().doubleValue() >= 40)
                .sorted(Comparator.comparingDouble((Task t) -> t.getRiskScore().doubleValue()).reversed())
                .limit(5)
                .toList();

        int plannedMinutes = todaySchedules.stream()
                .filter(s -> s.getStartTime() != null && s.getEndTime() != null)
                .mapToInt(s -> (int) Duration.between(s.getStartTime(), s.getEndTime()).toMinutes())
                .sum();

        Map<String, Long> statusCount = active.stream()
                .collect(Collectors.groupingBy(Task::getStatus, Collectors.counting()));

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("todoCount", statusCount.getOrDefault(Task.STATUS_TODO, 0L));
        stats.put("inProgressCount", statusCount.getOrDefault(Task.STATUS_IN_PROGRESS, 0L));
        stats.put("highRiskCount", active.stream().filter(t -> t.getRiskScore().doubleValue() >= 40).count());
        stats.put("plannedMinutesToday", plannedMinutes);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("date", today.toString());
        data.put("schedules", todaySchedules);
        data.put("dueToday", dueToday);
        data.put("upcomingDdl", upcomingDdl);
        data.put("highRisk", highRisk);
        data.put("stats", stats);
        return data;
    }
}
