package com.timesbuddy.agent.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("agent_message")
public class AgentMessage {

    public static final String TYPE_TEXT = "TEXT";
    public static final String TYPE_TOOL_CALL = "TOOL_CALL";
    public static final String TYPE_TOOL_RESULT = "TOOL_RESULT";
    public static final String TYPE_ERROR = "ERROR";

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    private String agentRole;

    private String messageType;

    private String content;

    private String inputJson;

    private String outputJson;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
