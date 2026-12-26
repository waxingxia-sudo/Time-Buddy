package com.timesbuddy.agent.role;

import com.timesbuddy.agent.Agent;
import com.timesbuddy.agent.AgentContext;
import com.timesbuddy.agent.AgentResult;
import com.timesbuddy.agent.AgentToolService;
import com.timesbuddy.agent.LlmClient;
import com.timesbuddy.task.service.RiskCalculator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deadline Agent：基于规则算法的风险分数，给出 DDL 风险评估与解释（AI 只解释不改分）。
 */
@Component
@RequiredArgsConstructor
public class DeadlineAgent implements Agent {

    public static final String ROLE = "DEADLINE";

    private final AgentToolService tools;
    private final LlmClient llmClient;

    @Override
    public AgentResult execute(AgentContext ctx) {
        List<Map<String, Object>> tasks = tools.queryTasks(ctx.getUserId());
        List<Map<String, Object>> risks = new ArrayList<>();
        for (Map<String, Object> t : tasks) {
            Map<String, Object> r = tools.calculateDeadlineRisk(
                    ctx.getUserId(), (Long) t.get("taskId"));
            r.put("title", t.get("title"));
            r.put("deadline", t.get("deadline"));
            risks.add(r);
        }
        if (risks.isEmpty()) {
            return AgentResult.ok(ROLE, "当前没有进行中的任务，无 DDL 风险", Map.of("risks", risks, "suggestions", List.of()));
        }
        Map<String, Object> llm = llmClient.chatJson(
                "你是 DDL 风险评估 Agent。任务风险分数由规则算法 R=0.40U+0.35W+0.25P 计算，"
                        + "你只能解释分数与给出建议，严禁修改分数。只输出 JSON："
                        + "{\"summary\":\"一句话总评\",\"risks\":[{\"taskId\":123,\"reason\":\"风险原因\"}],"
                        + "\"suggestions\":[\"建议1\"]}",
                "任务与规则风险分如下（JSON）：" + toJson(risks));
        List<Map<String, Object>> llmRisks = castList(llm.get("risks"));
        Map<Long, String> reasonById = new LinkedHashMap<>();
        if (llmRisks != null) {
            for (Map<String, Object> r : llmRisks) {
                Object id = r.get("taskId");
                if (id != null && r.get("reason") != null) {
                    reasonById.put(Long.valueOf(id.toString()), r.get("reason").toString());
                }
            }
        }
        for (Map<String, Object> r : risks) {
            String reason = reasonById.get(((Number) r.get("taskId")).longValue());
            if (reason != null) {
                r.put("reason", reason);
            }
            r.put("level", RiskCalculator.level(((Number) r.get("riskScore")).doubleValue()));
        }
        String summary = llm.get("summary") == null ? "已完成 DDL 风险评估" : llm.get("summary").toString();
        List<String> suggestions = toStringList(llm.get("suggestions"));
        return AgentResult.ok(ROLE, summary, Map.of("risks", risks, "suggestions", suggestions));
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castList(Object v) {
        if (!(v instanceof List<?> list)) {
            return null;
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : list) {
            if (o instanceof Map<?, ?> m) {
                out.add((Map<String, Object>) m);
            }
        }
        return out;
    }

    private List<String> toStringList(Object v) {
        List<String> out = new ArrayList<>();
        if (v instanceof List<?> list) {
            for (Object o : list) {
                if (o != null) {
                    out.add(o.toString());
                }
            }
        }
        return out;
    }

    private String toJson(Object o) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(o);
        } catch (Exception e) {
            return o.toString();
        }
    }
}
