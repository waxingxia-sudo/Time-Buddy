package com.timesbuddy.task.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("task_subtask")
public class Subtask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private String title;

    private String description;

    private Integer estimatedMinutes;

    private LocalDateTime deadline;

    private Integer sortOrder;

    private String status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
