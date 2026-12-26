package com.timesbuddy.agent;

import java.util.Map;

/**
 * 统一 Agent 接口：所有专业 Agent 与总控 Agent 均实现此接口。
 */
public interface Agent {

    AgentResult execute(AgentContext context);
}
