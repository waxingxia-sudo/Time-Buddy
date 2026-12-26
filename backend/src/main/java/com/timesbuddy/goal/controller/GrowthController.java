package com.timesbuddy.goal.controller;

import com.timesbuddy.common.Result;
import com.timesbuddy.goal.entity.GrowthRecord;
import com.timesbuddy.goal.service.GrowthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/growth")
@RequiredArgsConstructor
public class GrowthController {

    private final GrowthService growthService;

    @GetMapping("/summary")
    public Result<Map<String, Object>> summary() {
        return Result.success(growthService.summary());
    }

    @GetMapping("/records")
    public Result<List<GrowthRecord>> records() {
        return Result.success(growthService.records());
    }
}
