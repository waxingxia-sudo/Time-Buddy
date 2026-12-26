package com.timesbuddy.agent;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.timesbuddy.common.BusinessException;
import com.timesbuddy.goal.entity.GrowthRecord;
import com.timesbuddy.security.JwtUtil;
import com.timesbuddy.task.entity.Schedule;
import com.timesbuddy.task.entity.Task;
import com.timesbuddy.task.mapper.ScheduleMapper;
import com.timesbuddy.task.mapper.TaskMapper;
import com.timesbuddy.task.service.RiskCalculator;
import com.timesbuddy.task.service.ScheduleService;
import com.timesbuddy.user.entity.UserPreference;
import com.timesbuddy.user.mapper.UserPreferenceMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Agent 受控工具集：6 个只读工具 + 2 个草案工具 + 1 个确认后应用（见 PlanningService.confirmPlan）。
 * 全部查询强制附加 userId 条件，Agent 永远只能访问当前用户的数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentToolService {

    public static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final TaskMapper taskMapper;
    private final ScheduleMapper scheduleMapper;
    private final UserPreferenceMapper preferenceMapper;
    private final RiskCalculator riskCalculator;
    private final ScheduleService scheduleService;
    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;

    // ---------- 只读工具 1：查询任务 ----------
    public List<Map<String, Object>> queryTasks(Long userId) {
        List<Task> tasks = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getUserId, userId)
                .in(Task::getStatus, Task.STATUS_TODO, Task.STATUS_IN_PROGRESS)
                .orderByAsc(Task::getDeadline));
        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> data = new ArrayList<>();
        for (Task t : tasks) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("taskId", t.getId());
            m.put("title", t.getTitle());
            m.put("taskType", t.getTaskType());
            m.put("priority", t.getPriority());
            m.put("deadline", t.getDeadline() == null ? null : t.getDeadline().format(TS));
            m.put("estimatedMinutes", t.getEstimatedMinutes());
            m.put("progress", t.getProgress());
            m.put("riskScore", riskCalculator.calculate(t, now));
            data.add(m);
        }
        return data;
    }

    // ---------- 只读工具 2：查询日程 ----------
    public List<Map<String, Object>> querySchedules(Long userId, LocalDate from, LocalDate to) {
        List<Schedule> list = scheduleMapper.selectList(new LambdaQueryWrapper<Schedule>()
                .eq(Schedule::getUserId, userId)
                .ge(Schedule::getScheduleDate, from)
                .le(Schedule::getScheduleDate, to)
                .in(Schedule::getStatus, "PLANNED", "DONE")
                .orderByAsc(Schedule::getStartTime));
        List<Map<String, Object>> data = new ArrayList<>();
        for (Schedule s : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("scheduleId", s.getId());
            m.put("title", s.getTitle());
            m.put("startTime", s.getStartTime().format(TS));
            m.put("endTime", s.getEndTime().format(TS));
            m.put("source", s.getSource());
            data.add(m);
        }
        return data;
    }

    // ---------- 只读工具 3：查询偏好 ----------
    public Map<String, Object> queryPreferences(Long userId) {
        UserPreference p = preferenceMapper.selectOne(new LambdaQueryWrapper<UserPreference>()
                .eq(UserPreference::getUserId, userId));
        if (p == null) {
            return Map.of("dailyAvailableMinutes", 240, "preferredStartTime", "08:00",
                    "preferredEndTime", "22:00", "restDuration", 10, "planningStyle", "BALANCED");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("dailyAvailableMinutes", p.getDailyAvailableMinutes());
        m.put("preferredStartTime", p.getPreferredStartTime() == null ? "08:00" : p.getPreferredStartTime().toString());
        m.put("preferredEndTime", p.getPreferredEndTime() == null ? "22:00" : p.getPreferredEndTime().toString());
        m.put("restDuration", p.getRestDuration());
        m.put("planningStyle", p.getPlanningStyle());
        return m;
    }

    // ---------- 只读工具 4：计算任务 DDL 风险（规则算法，AI 不改分） ----------
    public Map<String, Object> calculateDeadlineRisk(Long userId, Long taskId) {
        Task t = taskMapper.selectById(taskId);
        if (t == null || !t.getUserId().equals(userId)) {
            throw new BusinessException("任务不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        double risk = riskCalculator.calculate(t, now);
        Map<String, Object> explanation = new LinkedHashMap<>();
        if (t.getDeadline() != null) {
            long remainMin = Duration.between(now, t.getDeadline()).toMinutes();
            explanation.put("remainMinutes", Math.max(0, remainMin));
            int est = t.getEstimatedMinutes() == null ? 60 : t.getEstimatedMinutes();
            explanation.put("remainWorkMinutes", Math.round(est * (100 - t.getProgress()) / 100.0));
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("taskId", taskId);
        m.put("title", t.getTitle());
        m.put("riskScore", risk);
        m.put("level", RiskCalculator.level(risk));
        m.put("explanation", explanation);
        return m;
    }

    // ---------- 只读工具 5：检测日程时间冲突 ----------
    public List<Map<String, Object>> checkScheduleConflict(Long userId, String start, String end) {
        LocalDateTime s = parseTime(start);
        LocalDateTime e = parseTime(end);
        return scheduleService.conflictsOf(userId, s, e, null).stream()
                .map(sc -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("scheduleId", sc.getId());
                    m.put("title", sc.getTitle());
                    m.put("startTime", sc.getStartTime().format(TS));
                    m.put("endTime", sc.getEndTime().format(TS));
                    return m;
                }).toList();
    }

    // ---------- 草案工具 6：AI 拆解子任务（只产出草案，不落库） ----------
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> generateSubtasksDraft(String taskText, int max) {
        Map<String, Object> result = llmClient.chatJson(
                "你是学习任务拆解专家。把任务拆解为不超过 " + max + " 个可执行的子任务，"
                        + "每个子任务给出预计耗时（分钟）。只输出 JSON，格式："
                        + "{\"subtasks\":[{\"title\":\"子任务名\",\"description\":\"简要说明\",\"estimatedMinutes\":60}]}",
                "待拆解任务：" + taskText);
        Object v = result.get("subtasks");
        if (!(v instanceof List<?> list)) {
            throw new BusinessException("模型输出的子任务格式不合法");
        }
        List<Map<String, Object>> drafts = new ArrayList<>();
        for (Object o : list) {
            if (o instanceof Map<?, ?> m && m.get("title") != null) {
                Map<String, Object> d = new LinkedHashMap<>();
                d.put("title", truncate(m.get("title").toString(), 200));
                d.put("description", m.get("description") == null ? null : truncate(m.get("description").toString(), 500));
                d.put("estimatedMinutes", toInt(m.get("estimatedMinutes"), 60));
                drafts.add(d);
            }
            if (drafts.size() >= max) {
                break;
            }
        }
        return drafts;
    }

    // ---------- 草案工具 7：生成日程安排草案（只产出草案，不落库） ----------
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> generateScheduleDraft(String planningContext) {
        Map<String, Object> result = llmClient.chatJson(
                "你是时间安排专家。根据用户的任务、已有日程、偏好和「规划硬性要求」，生成覆盖整个规划期的日程安排草案。"
                        + "要求：日程分布到多个日期、临近截止逐渐加密；每天最多 3 条、单条 45-120 分钟；相邻日程预留休息；"
                        + "优先安排高紧迫度任务；taskId=0 表示不关联任务的自由时段（健身、运动等）；"
                        + "条目标题写具体复习/活动内容，不要照抄任务名。只输出 JSON，格式："
                        + "{\"scheduleItems\":[{\"taskId\":123,\"title\":\"信息论复习：第1-2章 概念梳理\",\"startTime\":\"2026-01-01 08:00:00\",\"endTime\":\"2026-01-01 09:30:00\"}]}",
                planningContext);
        Object v = result.get("scheduleItems");
        if (!(v instanceof List<?> list)) {
            throw new BusinessException("模型输出的日程格式不合法");
        }
        List<Map<String, Object>> drafts = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> m)) {
                continue;
            }
            try {
                LocalDateTime start = parseTime(m.get("startTime").toString());
                LocalDateTime end = parseTime(m.get("endTime").toString());
                if (!end.isAfter(start)) {
                    continue;
                }
                Map<String, Object> d = new LinkedHashMap<>();
                d.put("taskId", toLong(m.get("taskId")));
                d.put("title", truncate(m.get("title") == null ? "学习安排" : m.get("title").toString(), 200));
                d.put("startTime", start.format(TS));
                d.put("endTime", end.format(TS));
                drafts.add(d);
            } catch (Exception e) {
                log.debug("忽略无法解析的日程草案: {}", o);
            }
        }
        return drafts;
    }

    // ---------- 辅助 ----------
    public String toJsonSafe(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }

    public static LocalDateTime parseTime(String s) {
        if (s == null) {
            throw new BusinessException("时间不能为空");
        }
        String v = s.trim().replace('T', ' ');
        if (v.length() == 16) {
            v = v + ":00";
        }
        try {
            return LocalDateTime.parse(v, TS);
        } catch (Exception e) {
            throw new BusinessException("时间格式不合法：" + s);
        }
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private Integer toInt(Object v, int def) {
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return v == null ? def : Integer.parseInt(v.toString());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private Long toLong(Object v) {
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return v == null ? null : Long.parseLong(v.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
