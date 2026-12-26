package com.timesbuddy.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalTime;

@Data
public class UpdatePreferenceRequest {

    @Min(30)
    @Max(960)
    private Integer dailyAvailableMinutes;

    private LocalTime preferredStartTime;

    private LocalTime preferredEndTime;

    @Min(0)
    @Max(120)
    private Integer restDuration;

    private String planningStyle;
}
