package com.timesbuddy.task.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SubtaskRequest {

    @NotBlank(message = "子任务标题不能为空")
    @Size(max = 200, message = "子任务标题最长 200 字")
    private String title;

    private String description;

    private Integer estimatedMinutes;

    private Integer sortOrder;

    private String status;
}
