package com.timesbuddy.goal.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("growth_record")
public class GrowthRecord {

    public static final String TYPE_TASK_DONE = "TASK_DONE";
    public static final String TYPE_NO_DELAY = "NO_DELAY";
    public static final String TYPE_GOAL_DONE = "GOAL_DONE";
    public static final String TYPE_POINT = "POINT";

    public static final int POINTS_TASK_DONE = 5;
    public static final int POINTS_NO_DELAY = 10;
    public static final int POINTS_GOAL_DONE = 20;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String recordType;

    private Long relatedId;

    private Integer points;

    private String description;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
