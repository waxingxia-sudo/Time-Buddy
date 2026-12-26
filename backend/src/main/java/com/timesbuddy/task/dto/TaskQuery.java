package com.timesbuddy.task.dto;

import lombok.Data;

@Data
public class TaskQuery {

    private Integer page = 1;
    private Integer size = 10;
    private String taskType;
    private String status;
    private Integer priority;
    private Long projectId;
    private String keyword;
}
