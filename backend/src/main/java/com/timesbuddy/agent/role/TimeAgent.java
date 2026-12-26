package com.timesbuddy.agent.role;

import com.timesbuddy.agent.Agent;
import com.timesbuddy.agent.AgentContext;
import com.timesbuddy.agent.AgentResult;
import com.timesbuddy.agent.AgentToolService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Time Agent：结合任务、已有日程与用户偏好，生成日程安排草案（草案不落库）。
 */
@Component
@RequiredArgsConstructor
public class TimeAgent implements Agent {

    public static final String ROLE = "TIME";

    private final AgentToolService tools;

    @Override
    public AgentResult execute(AgentContext ctx) {
        Long userId = ctx.getUserId();
        LocalDate today = LocalDate.now();
        List<Map<String, Object>> tasks = tools.queryTasks(userId);
        if (tasks.isEmpty()) {
            return AgentResult.ok(ROLE, "暂无进行中的任务，无需生成日程草案",
                    Map.of("scheduleItems", List.of()));
        }
        List<Map<String, Object>> schedules = tools.querySchedules(userId, today, today.plusDays(7));
        Map<String, Object> prefs = tools.queryPreferences(userId);

        // 规划期右边界：所有任务里最晚的截止日期（无则默认 6 天）
        LocalDate maxDeadline = today.plusDays(6);
        for (Map<String, Object> t : tasks) {
            Object d = t.get("deadline");
            if (d != null) {
                try {
                    LocalDate dl = LocalDate.parse(d.toString().substring(0, 10));
                    if (dl.isAfter(maxDeadline)) {
                        maxDeadline = dl;
                    }
                } catch (Exception ignore) {
                    // deadline 格式异常时不扩大规划期
                }
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("今天是 ").append(today).append("。用户目标：").append(ctx.getIntent()).append("\n");
        sb.append("规划期：").append(today).append(" 到 ").append(maxDeadline).append("\n");
        sb.append("用户偏好：").append(tools.toJsonSafe(prefs)).append("\n");
        sb.append("进行中的任务（taskId/标题/截止/预计分钟/进度/风险分）：\n");
        for (Map<String, Object> t : tasks) {
            sb.append("- ").append(tools.toJsonSafe(t)).append("\n");
        }
        sb.append("未来 7 天已有日程：\n");
        if (schedules.isEmpty()) {
            sb.append("（无）\n");
        } else {
            for (Map<String, Object> s : schedules) {
                sb.append("- ").append(tools.toJsonSafe(s)).append("\n");
            }
        }
        sb.append("\n规划硬性要求：\n")
                .append("1. 日程必须分布在整个规划期的多个日期，临近截止逐渐加密，严禁全部堆在前几天。\n")
                .append("2. 每天最多 3 条；单条 45-120 分钟；同一任务每天最多 2 条；相邻日程间隔 10 分钟以上。\n")
                .append("3. 用户目标里提到但任务列表中没有的活动（如健身、运动、休息），用 taskId=0 作为自由时段安排进去，标题写明活动。\n")
                .append("4. 条目标题写具体内容（如「信息论复习：第1-2章 概念梳理」），不要照抄任务名。\n")
                .append("5. 总条数不超过 12 条。\n");

        List<Map<String, Object>> items = tools.generateScheduleDraft(sb.toString());
        return AgentResult.ok(ROLE, "已生成 " + items.size() + " 条日程安排草案",
                Map.of("scheduleItems", items));
    }
}
