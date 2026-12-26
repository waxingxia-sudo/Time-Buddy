package com.timesbuddy.agent;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * 统一返回结构：{success, agentRole, summary, data}
 */
@Data
@AllArgsConstructor
public class AgentResult {

    private boolean success;
    private String agentRole;
    private String summary;
    private Map<String, Object> data;

    public static AgentResult ok(String agentRole, String summary, Map<String, Object> data) {
        return new AgentResult(true, agentRole, summary, data == null ? new HashMap<>() : data);
    }

    public static AgentResult fail(String agentRole, String message) {
        Map<String, Object> data = new HashMap<>();
        data.put("error", message);
        return new AgentResult(false, agentRole, message, data);
    }
}
