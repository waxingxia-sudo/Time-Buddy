package com.timesbuddy.goal.controller;

import com.timesbuddy.common.Result;
import com.timesbuddy.goal.entity.Goal;
import com.timesbuddy.goal.service.GoalService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/goals")
@RequiredArgsConstructor
public class GoalController {

    private final GoalService goalService;

    @GetMapping
    public Result<List<Goal>> list() {
        return Result.success(goalService.list());
    }

    @PostMapping
    public Result<Goal> create(@RequestBody Goal goal) {
        return Result.success(goalService.create(goal));
    }

    @PutMapping("/{id}")
    public Result<Goal> update(@PathVariable Long id, @RequestBody Goal patch) {
        return Result.success(goalService.update(id, patch));
    }

    @PutMapping("/{id}/complete")
    public Result<Goal> complete(@PathVariable Long id) {
        return Result.success(goalService.complete(id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        goalService.delete(id);
        return Result.success();
    }
}
