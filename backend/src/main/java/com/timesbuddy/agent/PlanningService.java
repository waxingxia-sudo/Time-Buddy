package com.timesbuddy.agent;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.timesbuddy.agent.entity.AgentMessage;
import com.timesbuddy.agent.entity.AgentPlan;
import com.timesbuddy.agent.entity.AgentSession;
import com.timesbuddy.agent.mapper.AgentMessageMapper;
import com.timesbuddy.agent.mapper.AgentPlanMapper;
import com.timesbuddy.agent.mapper.AgentSessionMapper;
import com.timesbuddy.common.BusinessException;
import com.timesbuddy.common.ResultCode;
import com.timesbuddy.task.entity.Task;
import com.timesbuddy.task.mapper.TaskMapper;
import com.timesbuddy.task.service.RiskCalculator;
import com.timesbuddy.task.service.ScheduleService;
import com.timesbuddy.task.service.TaskService;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 规划服务：发起规划（异步多 Agent）、查看会话/方案、确认（事务写入、幂等）、拒绝。
 * AI 产物永远是草案：PENDING 方案必须经用户确认才会写正式日程。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlanningService {

    private final AgentSessionMapper sessionMapper;
    private final AgentMessageMapper messageMapper;
    private final AgentPlanMapper planMapper;
    private final OrchestratorAgent orchestratorAgent;
    private final LlmClient llmClient;
    private final ScheduleService scheduleService;
    private final TaskService taskService;
    private final TaskMapper taskMapper;
    private final RiskCalculator riskCalculator;
    private final AgentToolService agentToolService;
    private final ObjectMapper objectMapper;

    private ExecutorService executor;

    @PostConstruct
    public void init() {
        executor = Executors.newFixedThreadPool(4, r -> {
            Thread t = new Thread(r, "agent-worker");
            t.setDaemon(true);
            return t;
        });
    }

    @PreDestroy
    public void destroy() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    // ---------- 发起规划 ----------

    public Map<String, Object> startPlanning(Long userId, String goal, boolean replan) {
        if (goal == null || goal.isBlank()) {
            throw new BusinessException("请描述你的规划目标");
        }
        if (!llmClient.available()) {
            throw new BusinessException("大模型服务未配置（缺少 DEEPSEEK_API_KEY），无法发起 AI 规划");
        }
        AgentSession session = new AgentSession();
        session.setUserId(userId);
        session.setSessionType(replan ? AgentSession.TYPE_REPLAN : AgentSession.TYPE_PLANNING);
        session.setTitle(truncate(goal.trim(), 200));
        session.setStatus(AgentSession.STATUS_RUNNING);
        sessionMapper.insert(session);

        Long sessionId = session.getId();
        executor.submit(() -> runPlanning(sessionId, userId, goal.trim()));
        return Map.of("sessionId", sessionId);
    }

    @SuppressWarnings("unchecked")
    private void runPlanning(Long sessionId, Long userId, String goal) {
        try {
            AgentContext ctx = new AgentContext();
            ctx.setUserId(userId);
            ctx.setSessionId(sessionId);
            ctx.setIntent(goal);
            Map<String, Object> content = orchestratorAgent.execute(ctx).getData();

            AgentPlan plan = new AgentPlan();
            plan.setUserId(userId);
            plan.setSessionId(sessionId);
            plan.setPlanTitle(truncate(String.valueOf(content.getOrDefault("planTitle", "智能学习规划方案")), 200));
            plan.setPlanContent(objectMapper.writeValueAsString(content));
            plan.setEvaluation(content.get("evaluation") == null ? null : content.get("evaluation").toString());
            plan.setStatus(AgentPlan.STATUS_PENDING);
            planMapper.insert(plan);

            AgentSession session = sessionMapper.selectById(sessionId);
            session.setStatus(AgentSession.STATUS_FINISHED);
            session.setFinishTime(LocalDateTime.now());
            sessionMapper.updateById(session);
            log.info("规划完成 sessionId={} planItems={}", sessionId,
                    content.get("scheduleItems") instanceof List<?> l ? l.size() : 0);
        } catch (Exception e) {
            log.error("规划失败 sessionId={}", sessionId, e);
            saveError(sessionId, e.getMessage());
            AgentSession session = sessionMapper.selectById(sessionId);
            if (session != null) {
                session.setStatus(AgentSession.STATUS_FAILED);
                session.setFinishTime(LocalDateTime.now());
                sessionMapper.updateById(session);
            }
        }
    }

    private void saveError(Long sessionId, String message) {
        AgentMessage m = new AgentMessage();
        m.setSessionId(sessionId);
        m.setAgentRole("SYSTEM");
        m.setMessageType(AgentMessage.TYPE_ERROR);
        m.setContent(message == null ? "未知错误" : truncate(message, 1000));
        try {
            messageMapper.insert(m);
        } catch (Exception ignored) {
        }
    }

    // ---------- 查看 ----------

    public List<AgentSession> sessions(Long userId) {
        return sessionMapper.selectList(new LambdaQueryWrapper<AgentSession>()
                .eq(AgentSession::getUserId, userId)
                .orderByDesc(AgentSession::getId)
                .last("LIMIT 20"));
    }

    public Map<String, Object> sessionView(Long userId, Long sessionId) {
        AgentSession session = sessionMapper.selectById(sessionId);
        if (session == null || !session.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "会话不存在");
        }
        List<AgentMessage> messages = messageMapper.selectList(new LambdaQueryWrapper<AgentMessage>()
                .eq(AgentMessage::getSessionId, sessionId)
                .orderByAsc(AgentMessage::getId));
        AgentPlan plan = planMapper.selectOne(new LambdaQueryWrapper<AgentPlan>()
                .eq(AgentPlan::getSessionId, sessionId)
                .orderByDesc(AgentPlan::getId)
                .last("LIMIT 1"));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("session", session);
        data.put("messages", messages);
        data.put("planId", plan == null ? null : plan.getId());
        return data;
    }

    public Map<String, Object> planView(Long userId, Long planId) {
        AgentPlan plan = ownedPlan(userId, planId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("plan", plan);
        try {
            data.put("content", objectMapper.readValue(plan.getPlanContent(), Map.class));
        } catch (Exception e) {
            data.put("content", Map.of());
        }
        return data;
    }

    public List<AgentPlan> pendingPlans(Long userId) {
        return planMapper.selectList(new LambdaQueryWrapper<AgentPlan>()
                .eq(AgentPlan::getUserId, userId)
                .eq(AgentPlan::getStatus, AgentPlan.STATUS_PENDING)
                .orderByDesc(AgentPlan::getId));
    }

    // ---------- 确认 / 拒绝 ----------

    @Transactional
    public AgentPlan confirmPlan(Long userId, Long planId) {
        AgentPlan plan = ownedPlan(userId, planId);
        if (AgentPlan.STATUS_APPLIED.equals(plan.getStatus())
                || AgentPlan.STATUS_CONFIRMED.equals(plan.getStatus())) {
            return plan; // 幂等：重复确认不重复写日程
        }
        if (!AgentPlan.STATUS_PENDING.equals(plan.getStatus())) {
            throw new BusinessException("当前方案状态（" + plan.getStatus() + "）不允许确认");
        }
        Map<String, Object> content;
        try {
            content = objectMapper.readValue(plan.getPlanContent(), Map.class);
        } catch (Exception e) {
            throw new BusinessException("方案内容损坏，无法确认");
        }

        Object itemsObj = content.get("scheduleItems");
        if (itemsObj instanceof List<?> items) {
            for (Object o : items) {
                if (o instanceof Map<?, ?> m) {
                    Long taskId = toLong(m.get("taskId"));
                    LocalDateTime start = AgentToolService.parseTime(String.valueOf(m.get("startTime")));
                    LocalDateTime end = AgentToolService.parseTime(String.valueOf(m.get("endTime")));
                    scheduleService.createFromPlan(userId, taskId,
                            truncate(String.valueOf(m.get("title")), 200), start, end);
                }
            }
        }
        Object draftsObj = content.get("subtaskDrafts");
        if (draftsObj instanceof List<?> drafts) {
            for (Object o : drafts) {
                if (o instanceof Map<?, ?> m && m.get("taskId") != null) {
                    Long taskId = toLong(m.get("taskId"));
                    Object subs = m.get("subtasks");
                    if (taskId != null && subs instanceof List<?> list && !list.isEmpty()) {
                        taskService.saveSubtaskDrafts(taskId, (List<Map<String, Object>>) castMaps(list));
                    }
                }
            }
        }
        plan.setStatus(AgentPlan.STATUS_APPLIED);
        plan.setConfirmTime(LocalDateTime.now());
        planMapper.updateById(plan);
        return plan;
    }

    public AgentPlan rejectPlan(Long userId, Long planId) {
        AgentPlan plan = ownedPlan(userId, planId);
        if (AgentPlan.STATUS_REJECTED.equals(plan.getStatus())) {
            return plan;
        }
        if (!AgentPlan.STATUS_PENDING.equals(plan.getStatus())) {
            throw new BusinessException("当前方案状态（" + plan.getStatus() + "）不允许拒绝");
        }
        plan.setStatus(AgentPlan.STATUS_REJECTED);
        planMapper.updateById(plan);
        return plan;
    }

    // ---------- 每日建议 / 自然语言解析 ----------

    /** 任务详情页的 AI 拆解：产出子任务草案（不落库），用户应用后才写入 */
    public Map<String, Object> generateSubtaskDrafts(Long userId, Long taskId) {
        if (!llmClient.available()) {
            throw new BusinessException("大模型服务未配置（缺少 DEEPSEEK_API_KEY），AI 拆解暂不可用");
        }
        Task task = taskMapper.selectById(taskId);
        if (task == null || !task.getUserId().equals(userId)) {
            throw new BusinessException("任务不存在");
        }
        StringBuilder text = new StringBuilder("任务：").append(task.getTitle());
        if (task.getDeadline() != null) {
            text.append("，截止 ").append(task.getDeadline().format(AgentToolService.TS));
        }
        if (task.getEstimatedMinutes() != null) {
            text.append("，预计 ").append(task.getEstimatedMinutes()).append(" 分钟");
        }
        if (task.getDescription() != null && !task.getDescription().isBlank()) {
            text.append("，说明：").append(truncate(task.getDescription(), 300));
        }
        List<Map<String, Object>> drafts = agentToolService.generateSubtasksDraft(text.toString(), 6);
        return Map.of("taskId", taskId, "drafts", drafts);
    }

    public Map<String, Object> dailyAdvice(Long userId) {
        if (llmClient.available()) {
            try {
                List<Task> active = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                        .eq(Task::getUserId, userId)
                        .in(Task::getStatus, Task.STATUS_TODO, Task.STATUS_IN_PROGRESS)
                        .orderByAsc(Task::getDeadline)
                        .last("LIMIT 8"));
                StringBuilder sb = new StringBuilder("今天是 ").append(LocalDate.now())
                        .append("。我当前的任务（按截止时间排序）：\n");
                for (Task t : active) {
                    sb.append("- ").append(t.getTitle())
                            .append("，截止 ").append(t.getDeadline() == null ? "未设置" : t.getDeadline())
                            .append("，进度 ").append(t.getProgress()).append("%\n");
                }
                if (active.isEmpty()) {
                    sb.append("（今天没有未完成任务）");
                }
                String advice = llmClient.chat(
                        "你是大学生的时间管理伙伴。基于任务列表给出今日建议：先做什么、如何分配时间、"
                                + "提醒风险。150 字以内，语气友好务实。",
                        sb.toString(), false);
                return Map.of("advice", advice, "source", "LLM");
            } catch (Exception e) {
                log.warn("AI 每日建议生成失败，降级为规则建议: {}", e.getMessage());
            }
        }
        return Map.of("advice", ruleAdvice(userId), "source", "RULE");
    }

    private String ruleAdvice(Long userId) {
        List<Task> active = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getUserId, userId)
                .in(Task::getStatus, Task.STATUS_TODO, Task.STATUS_IN_PROGRESS));
        LocalDateTime now = LocalDateTime.now();
        long high = active.stream()
                .filter(t -> riskCalculator.calculate(t, now) >= 70).count();
        long middle = active.stream()
                .filter(t -> {
                    double r = riskCalculator.calculate(t, now);
                    return r >= 40 && r < 70;
                }).count();
        if (active.isEmpty()) {
            return "今天没有未完成任务，可以整理知识库或提前规划下周目标。";
        }
        StringBuilder sb = new StringBuilder("（规则建议，未配置大模型）优先处理");
        if (high > 0) {
            sb.append(" ").append(high).append(" 个高风险任务");
        }
        if (middle > 0) {
            sb.append(high > 0 ? " 和 " : " ").append(middle).append(" 个中等风险任务");
        }
        sb.append("，从最接近截止时间的任务开始，先推进 25 分钟。");
        return sb.toString();
    }

    public Map<String, Object> parseTask(Long userId, String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("请输入任务描述");
        }
        if (!llmClient.available()) {
            throw new BusinessException("大模型服务未配置（缺少 DEEPSEEK_API_KEY），请手动填写任务");
        }
        Map<String, Object> parsed = llmClient.chatJson(
                "把用户的一段自然语言解析为任务信息。今天是 "
                        + java.time.LocalDate.now()
                        + "，相对时间（如“两周后”“下周五”“明天”）必须以今天为基准换算成具体日期。"
                        + "taskType 只能是 ASSIGNMENT/EXAM/COMPETITION/PROJECT/PERSONAL 之一；"
                        + "priority 是 1（高）/2（中）/3（低）；deadline 是 \"yyyy-MM-dd HH:mm:ss\" 格式，无法确定具体时间就为 null；"
                        + "estimatedMinutes 是整数分钟。只输出 JSON："
                        + "{\"title\":\"...\",\"taskType\":\"...\",\"priority\":2,\"deadline\":null,\"estimatedMinutes\":null,\"description\":\"...\"}",
                text);
        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("title", truncate(str(parsed.get("title"), text), 200));
        String type = str(parsed.get("taskType"), "ASSIGNMENT");
        draft.put("taskType", List.of("ASSIGNMENT", "EXAM", "COMPETITION", "PROJECT", "PERSONAL").contains(type)
                ? type : "ASSIGNMENT");
        int priority = (int) (long) toLong(parsed.get("priority"), 2L);
        draft.put("priority", Math.max(1, Math.min(3, priority)));
        draft.put("deadline", parsed.get("deadline") == null ? null
                : AgentToolService.parseTime(parsed.get("deadline").toString())
                .format(AgentToolService.TS));
        long est = toLong(parsed.get("estimatedMinutes"), 60L);
        draft.put("estimatedMinutes", Math.max(10, Math.min(1440, est)));
        draft.put("description", parsed.get("description"));
        return Map.of("draft", draft, "source", "AI");
    }

    // ---------- 内部 ----------

    private AgentPlan ownedPlan(Long userId, Long planId) {
        AgentPlan plan = planMapper.selectById(planId);
        if (plan == null || !plan.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "方案不存在");
        }
        return plan;
    }

    private List<?> castMaps(List<?> list) {
        List<Object> out = new ArrayList<>();
        for (Object o : list) {
            if (o instanceof Map<?, ?> m) {
                @SuppressWarnings("unchecked")
                Map<String, Object> cast = (Map<String, Object>) m;
                out.add(cast);
            }
        }
        return out;
    }

    private Long toLong(Object v, long def) {
        Long r = toLong(v);
        return r == null ? def : r;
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

    private String str(Object v, String def) {
        return v == null || v.toString().isBlank() ? def : v.toString();
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
