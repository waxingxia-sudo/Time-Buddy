package com.timesbuddy.agent;

import com.timesbuddy.task.entity.Schedule;
import com.timesbuddy.task.entity.Task;
import com.timesbuddy.user.entity.UserPreference;
import lombok.Data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Agent 执行上下文：携带用户标识、会话标识、用户意图与已装载的上下文数据。
 * blackboard 供总控与各专业 Agent 之间传递中间结果。
 */
@Data
public class AgentContext {

    private Long userId;
    private Long sessionId;
    private String intent;

    private UserPreference preference;
    private List<Task> tasks;
    private List<Schedule> schedules;

    private final Map<String, Object> blackboard = new HashMap<>();

    @SuppressWarnings("unchecked")
    public <T> T getBlackboard(String key) {
        return (T) blackboard.get(key);
    }
}
