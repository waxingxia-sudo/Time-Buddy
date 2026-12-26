package com.timesbuddy.task.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TaskRequest {

    @NotBlank(message = "任务标题不能为空")
    @Size(max = 200, message = "标题最长 200 字")
    private String title;

    private String description;

    private String taskType;

    @Min(1)
    @Max(3)
    private Integer priority;

    private String status;

    private Long projectId;

    private LocalDateTime startTime;

    private LocalDateTime deadline;

    private Integer estimatedMinutes;

    private Integer actualMinutes;

    private Integer progress;
}
