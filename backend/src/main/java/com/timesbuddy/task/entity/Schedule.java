package com.timesbuddy.task.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("schedule")
public class Schedule {

    public static final String SOURCE_MANUAL = "MANUAL";
    public static final String SOURCE_AI_PLAN = "AI_PLAN";

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private Long taskId;

    private String title;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private LocalDate scheduleDate;

    private String status;

    private String source;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
