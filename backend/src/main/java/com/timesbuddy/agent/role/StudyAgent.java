package com.timesbuddy.agent.role;

import com.timesbuddy.agent.Agent;
import com.timesbuddy.agent.AgentContext;
import com.timesbuddy.agent.AgentResult;
import com.timesbuddy.agent.AgentToolService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Study Agent：为最紧迫的任务生成子任务拆解草案（草案不落库），并按规划风格给出学习建议。
 */
@Component
@RequiredArgsConstructor
public class StudyAgent implements Agent {

    public static final String ROLE = "STUDY";

    private final AgentToolService tools;

    @Override
    public AgentResult execute(AgentContext ctx) {
        List<Map<String, Object>> tasks = tools.queryTasks(ctx.getUserId());
        if (tasks.isEmpty()) {
            return AgentResult.ok(ROLE, "暂无进行中的任务，无需拆解",
                    Map.of("subtaskDrafts", List.of(), "studyTips", List.of()));
        }
        List<Map<String, Object>> sorted = new ArrayList<>(tasks);
        // deadline 可能为 null（任务未设置截止时间），必须 nullsLast，否则 compareTo(null) 直接 NPE
        sorted.sort(Comparator.comparing(
                (Map<String, Object> t) -> (String) t.getOrDefault("deadline", "9999"),
                Comparator.nullsLast(Comparator.naturalOrder())));
        Map<String, Object> top = sorted.get(0);

        StringBuilder text = new StringBuilder();
        text.append("任务：").append(top.get("title"));
        if (top.get("deadline") != null) {
            text.append("，截止 ").append(top.get("deadline"));
        } else {
            text.append("（未设置截止时间）");
        }
        if (top.get("estimatedMinutes") != null) {
            text.append("，预计 ").append(top.get("estimatedMinutes")).append(" 分钟");
        }
        List<Map<String, Object>> drafts = tools.generateSubtasksDraft(text.toString(), 6);

        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("taskId", ((Number) top.get("taskId")).longValue());
        draft.put("taskTitle", top.get("title"));
        draft.put("subtasks", drafts);

        Map<String, Object> prefs = tools.queryPreferences(ctx.getUserId());
        List<String> tips = tipsByStyle(String.valueOf(prefs.getOrDefault("planningStyle", "BALANCED")));

        return AgentResult.ok(ROLE,
                "已为最紧迫任务「" + top.get("title") + "」生成 " + drafts.size() + " 个子任务草案",
                Map.of("subtaskDrafts", List.of(draft), "studyTips", tips));
    }

    private List<String> tipsByStyle(String style) {
        return switch (style) {
            case "FOCUSED" -> List.of("采用长时间块专注推进，单次 90 分钟，期间不切换任务",
                    "先完成最难的核心步骤，再做收尾整理");
            case "FLEXIBLE" -> List.of("以 30-45 分钟为小段灵活推进，完成一段即记录进度",
                    "保留缓冲时间应对临时变化，优先保证最重要的一段");
            default -> List.of("按 50 分钟学习 + 10 分钟休息的节奏推进",
                    "先啃高风险任务，碎片时间处理机械性子任务");
        };
    }
}
