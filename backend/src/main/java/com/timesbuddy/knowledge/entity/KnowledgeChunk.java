package com.timesbuddy.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("knowledge_chunk")
public class KnowledgeChunk {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long fileId;

    private Integer chunkIndex;

    private String content;

    private String vectorId;

    private Integer pageNumber;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
