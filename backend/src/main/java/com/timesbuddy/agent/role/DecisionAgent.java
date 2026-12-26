package com.timesbuddy.agent.role;

import com.timesbuddy.agent.Agent;
import com.timesbuddy.agent.AgentContext;
import com.timesbuddy.agent.AgentResult;
import com.timesbuddy.agent.LlmClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Decision Agent：汇总三个专业 Agent 的结论，产出方案标题、优缺点评估与最终建议。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DecisionAgent implements Agent {

    public static final String ROLE = "DECISION";

    private final LlmClient llmClient;

    @Override
    @SuppressWarnings("unchecked")
    public AgentResult execute(AgentContext ctx) {
        Map<String, Object> deadline = ctx.getBlackboard("deadline");
        Map<String, Object> study = ctx.getBlackboard("study");
        Map<String, Object> time = ctx.getBlackboard("time");

        int itemCount = time != null && time.get("scheduleItems") instanceof List<?> l ? l.size() : 0;
        String input = "用户目标：" + ctx.getIntent() + "\n"
                + "DDL Agent 结论：" + safeGet(deadline, "summary") + "\n"
                + "Study Agent 结论：" + safeGet(study, "summary") + "\n"
                + "Time Agent 结论：" + safeGet(time, "summary") + "\n"
                + "日程草案条数：" + itemCount + "\n";
        try {
            Map<String, Object> llm = llmClient.chatJson(
                    "你是决策 Agent，负责汇总各专业 Agent 的结论，形成一份待用户确认的学习规划方案。"
                            + "只输出 JSON：{\"planTitle\":\"方案标题（15字内）\",\"summary\":\"一句话总结\","
                            + "\"evaluation\":\"方案优缺点评估，2-3 句\",\"advice\":\"给用户的最重要建议，1-2 句\"}",
                    input);
            Map<String, Object> data = new HashMap<>();
            data.put("planTitle", truncate(str(llm.get("planTitle"), "智能学习规划方案"), 100));
            data.put("summary", truncate(str(llm.get("summary"), "已完成规划方案汇总"), 200));
            data.put("evaluation", truncate(str(llm.get("evaluation"), "方案综合了任务紧迫度、时间可行性与学习方式建议。"), 1000));
            data.put("advice", truncate(str(llm.get("advice"), "请检查方案后确认写入日程，或调整后重新规划。"), 500));
            return AgentResult.ok(ROLE, (String) data.get("summary"), data);
        } catch (Exception e) {
            // 决策文本生成失败不阻断方案生成——用确定性汇总兜底
            log.warn("DecisionAgent LLM 汇总失败，使用兜底文案: {}", e.getMessage());
            Map<String, Object> data = new HashMap<>();
            data.put("planTitle", "智能学习规划方案");
            data.put("summary", "已汇总各专业 Agent 结论");
            data.put("evaluation", "方案由 DDL 风险、任务拆解与时间安排三方结论汇总生成。");
            data.put("advice", "请检查方案后确认写入日程，或调整后重新规划。");
            return AgentResult.ok(ROLE, (String) data.get("summary"), data);
        }
    }

    private String safeGet(Map<String, Object> map, String key) {
        return map == null ? "（无）" : String.valueOf(map.getOrDefault(key, "（无）"));
    }

    private String str(Object v, String def) {
        return v == null || v.toString().isBlank() ? def : v.toString();
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
