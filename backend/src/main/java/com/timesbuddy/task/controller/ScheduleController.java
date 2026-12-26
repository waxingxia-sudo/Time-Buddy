package com.timesbuddy.task.controller;

import com.timesbuddy.common.Result;
import com.timesbuddy.task.dto.ScheduleRequest;
import com.timesbuddy.task.entity.Schedule;
import com.timesbuddy.task.service.ScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final ScheduleService scheduleService;

    @GetMapping
    public Result<List<Schedule>> range(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return Result.success(scheduleService.myRange(from, to));
    }

    @PostMapping
    public Result<Schedule> create(@Valid @RequestBody ScheduleRequest req) {
        return Result.success(scheduleService.create(req));
    }

    @PutMapping("/{id}")
    public Result<Schedule> update(@PathVariable Long id, @Valid @RequestBody ScheduleRequest req) {
        return Result.success(scheduleService.update(id, req));
    }

    @PutMapping("/{id}/status")
    public Result<Schedule> updateStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return Result.success(scheduleService.updateStatus(id, body.get("status")));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        scheduleService.delete(id);
        return Result.success();
    }
}
