package com.timesbuddy.agent;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.timesbuddy.agent.entity.AgentMessage;
import com.timesbuddy.agent.mapper.AgentMessageMapper;
import com.timesbuddy.agent.role.DeadlineAgent;
import com.timesbuddy.agent.role.DecisionAgent;
import com.timesbuddy.agent.role.StudyAgent;
import com.timesbuddy.agent.role.TimeAgent;
import com.timesbuddy.common.BusinessException;
import com.timesbuddy.task.entity.Schedule;
import com.timesbuddy.task.entity.Task;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 总控 Agent：组织上下文 → 调度专业 Agent → 校验汇总 → 产出结构化方案。
 * 专业 Agent 不直接写库，方案内容必须经过这里的结构校验与业务校验。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrchestratorAgent implements Agent {

    public static final String ROLE = "ORCHESTRATOR";
    private static final int MAX_SCHEDULE_ITEMS = 12;

    private final DeadlineAgent deadlineAgent;
    private final StudyAgent studyAgent;
    private final TimeAgent timeAgent;
    private final DecisionAgent decisionAgent;
    private final AgentToolService tools;
    private final AgentMessageMapper messageMapper;
    private final ObjectMapper objectMapper;

    @Override
    public AgentResult execute(AgentContext ctx) {
        AgentResult deadline = deadlineAgent.execute(ctx);
        persist(ctx, DeadlineAgent.ROLE, deadline);
        ctx.getBlackboard().put("deadline", deadline.getData());

        AgentResult study = studyAgent.execute(ctx);
        persist(ctx, StudyAgent.ROLE, study);
        ctx.getBlackboard().put("study", study.getData());

        AgentResult time = timeAgent.execute(ctx);
        persist(ctx, TimeAgent.ROLE, time);
        ctx.getBlackboard().put("time", time.getData());

        AgentResult decision = decisionAgent.execute(ctx);
        persist(ctx, DecisionAgent.ROLE, decision);
        ctx.getBlackboard().put("decision", decision.getData());

        Map<String, Object> content = buildPlanContent(ctx, deadline, study, time, decision);
        persist(ctx, ROLE, AgentResult.ok(ROLE, "方案已生成并通过校验，等待用户确认", content));
        return AgentResult.ok(ROLE, "方案已生成并通过校验，等待用户确认", content);
    }

    /** 结构校验 + 业务校验：过滤非法/冲突草案，绝不把脏数据交给用户确认 */
    @SuppressWarnings("unchecked")
    private Map<String, Object> buildPlanContent(AgentContext ctx, AgentResult deadline,
                                                 AgentResult study, AgentResult time, AgentResult decision) {
        Long userId = ctx.getUserId();
        LocalDate today = LocalDate.now();
        List<String> warnings = new ArrayList<>();

        // 任务归属集合
        Set<Long> validTaskIds = new HashSet<>();
        for (Map<String, Object> t : tools.queryTasks(userId)) {
            validTaskIds.add(((Number) t.get("taskId")).longValue());
        }

        // 已有日程（用于冲突预检）
        List<Map<String, Object>> existing = tools.querySchedules(userId, today, today.plusDays(7));
        List<LocalDateTime[]> existingRanges = new ArrayList<>();
        for (Map<String, Object> s : existing) {
            existingRanges.add(new LocalDateTime[]{
                    AgentToolService.parseTime(s.get("startTime").toString()),
                    AgentToolService.parseTime(s.get("endTime").toString())});
        }

        // 日程草案校验：先逐条验证合法性，再按日期轮转截断（避免全堆在前几天）
        List<Map<String, Object>> rawItems = time.getData() == null
                ? List.of() : (List<Map<String, Object>>) time.getData().getOrDefault("scheduleItems", List.of());
        List<Map<String, Object>> scheduleItems = new ArrayList<>();

        // 阶段一：逐条校验（任务归属 / taskId=0 自由时段 / 时间格式 / 与已有日程冲突）
        List<Object[]> valid = new ArrayList<>(); // [taskId(nullable), title, start, end]
        for (Map<String, Object> item : rawItems) {
            Long taskId = toLong(item.get("taskId"));
            boolean freeSlot = taskId == null || taskId == 0L; // 自由时段：健身、运动等非任务活动
            if (!freeSlot && !validTaskIds.contains(taskId)) {
                warnings.add("日程「" + item.get("title") + "」关联的任务无效，已移除");
                continue;
            }
            LocalDateTime start;
            LocalDateTime end;
            try {
                start = AgentToolService.parseTime(String.valueOf(item.get("startTime")));
                end = AgentToolService.parseTime(String.valueOf(item.get("endTime")));
            } catch (Exception e) {
                warnings.add("日程「" + item.get("title") + "」时间格式非法，已移除");
                continue;
            }
            if (!end.isAfter(start)) {
                warnings.add("日程「" + item.get("title") + "」时间区间无效，已移除");
                continue;
            }
            if (existingRanges.stream().anyMatch(r -> start.isBefore(r[1]) && end.isAfter(r[0]))) {
                warnings.add("日程「" + item.get("title") + "」与已有日程冲突，已移除");
                continue;
            }
            String title = item.get("title") == null ? "" : item.get("title").toString().trim();
            if (title.isEmpty()) {
                title = freeSlot ? "自由安排" : "任务日程";
            }
            if (title.length() > 60) {
                title = title.substring(0, 60);
            }
            valid.add(new Object[]{freeSlot ? null : taskId, title, start, end});
        }

        // 阶段二：按日期轮转挑选最多 12 条（轮转保证每个日期都有条目入选）
        valid.sort(Comparator.comparing(a -> (LocalDateTime) a[2]));
        Map<LocalDate, Deque<Object[]>> byDate = new LinkedHashMap<>();
        for (Object[] v : valid) {
            byDate.computeIfAbsent(((LocalDateTime) v[2]).toLocalDate(), k -> new ArrayDeque<>()).add(v);
        }
        List<Object[]> picked = new ArrayList<>();
        List<LocalDateTime[]> accepted = new ArrayList<>();
        boolean stuck = false;
        while (picked.size() < MAX_SCHEDULE_ITEMS && !byDate.isEmpty() && !stuck) {
            stuck = true;
            Iterator<Map.Entry<LocalDate, Deque<Object[]>>> it = byDate.entrySet().iterator();
            while (it.hasNext() && picked.size() < MAX_SCHEDULE_ITEMS) {
                Deque<Object[]> queue = it.next().getValue();
                Object[] v = queue.poll();
                if (queue.isEmpty()) {
                    it.remove();
                }
                LocalDateTime s = (LocalDateTime) v[2];
                LocalDateTime e = (LocalDateTime) v[3];
                if (accepted.stream().anyMatch(r -> s.isBefore(r[1]) && e.isAfter(r[0]))) {
                    continue; // 与已选条目重叠，丢弃该条
                }
                picked.add(v);
                accepted.add(new LocalDateTime[]{s, e});
                stuck = false;
            }
        }
        if (valid.size() > picked.size()) {
            warnings.add("日程草案超过上限，已按日期均衡截断");
        }
        for (Object[] v : picked) {
            LocalDateTime start = (LocalDateTime) v[2];
            LocalDateTime end = (LocalDateTime) v[3];
            Map<String, Object> ok = new LinkedHashMap<>();
            ok.put("taskId", v[0]); // null = 自由时段（不关联任务）
            ok.put("title", v[1]);
            ok.put("startTime", start.format(AgentToolService.TS));
            ok.put("endTime", end.format(AgentToolService.TS));
            ok.put("scheduleDate", start.toLocalDate().toString());
            scheduleItems.add(ok);
        }

        // 子任务草案校验
        List<Map<String, Object>> rawDrafts = study.getData() == null
                ? List.of() : (List<Map<String, Object>>) study.getData().getOrDefault("subtaskDrafts", List.of());
        List<Map<String, Object>> subtaskDrafts = new ArrayList<>();
        for (Map<String, Object> d : rawDrafts) {
            Long taskId = toLong(d.get("taskId"));
            if (taskId == null || !validTaskIds.contains(taskId)) {
                continue;
            }
            subtaskDrafts.add(d);
        }

        Map<String, Object> content = new LinkedHashMap<>();
        content.put("intent", ctx.getIntent());
        content.put("generatedAt", LocalDateTime.now().format(AgentToolService.TS));
        content.put("planTitle", decision.getData() == null ? "智能学习规划方案"
                : decision.getData().getOrDefault("planTitle", "智能学习规划方案"));
        content.put("evaluation", decision.getData() == null ? null : decision.getData().get("evaluation"));
        content.put("advice", decision.getData() == null ? null : decision.getData().get("advice"));
        content.put("scheduleItems", scheduleItems);
        content.put("subtaskDrafts", subtaskDrafts);
        content.put("risks", deadline.getData() == null ? List.of() : deadline.getData().getOrDefault("risks", List.of()));
        content.put("suggestions", deadline.getData() == null ? List.of() : deadline.getData().getOrDefault("suggestions", List.of()));
        content.put("warnings", warnings);
        return content;
    }

    private void persist(AgentContext ctx, String role, AgentResult result) {
        AgentMessage message = new AgentMessage();
        message.setSessionId(ctx.getSessionId());
        message.setAgentRole(role);
        message.setMessageType(AgentMessage.TYPE_TEXT);
        message.setContent(result.getSummary());
        message.setOutputJson(toJson(result.getData()));
        try {
            messageMapper.insert(message);
        } catch (Exception e) {
            log.warn("Agent 消息持久化失败: {}", e.getMessage());
        }
    }

    private String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return null;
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
