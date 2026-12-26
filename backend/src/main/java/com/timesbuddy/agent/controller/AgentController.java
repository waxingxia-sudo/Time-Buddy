package com.timesbuddy.agent.controller;

import com.timesbuddy.agent.LlmClient;
import com.timesbuddy.agent.PlanningService;
import com.timesbuddy.agent.entity.AgentPlan;
import com.timesbuddy.agent.entity.AgentSession;
import com.timesbuddy.common.Result;
import com.timesbuddy.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/agent")
@RequiredArgsConstructor
public class AgentController {

    private final PlanningService planningService;
    private final LlmClient llmClient;

    @GetMapping("/status")
    public Result<Map<String, Object>> status() {
        return Result.success(Map.of("llmAvailable", llmClient.available()));
    }

    @PostMapping("/planning")
    public Result<Map<String, Object>> planning(@RequestBody Map<String, Object> body) {
        String goal = String.valueOf(body.getOrDefault("goal", ""));
        boolean replan = Boolean.parseBoolean(String.valueOf(body.getOrDefault("replan", "false")));
        return Result.success(planningService.startPlanning(UserContext.get(), goal, replan));
    }

    @GetMapping("/sessions")
    public Result<List<AgentSession>> sessions() {
        return Result.success(planningService.sessions(UserContext.get()));
    }

    @GetMapping("/sessions/{id}")
    public Result<Map<String, Object>> session(@PathVariable Long id) {
        return Result.success(planningService.sessionView(UserContext.get(), id));
    }

    @GetMapping("/plans/pending")
    public Result<List<AgentPlan>> pendingPlans() {
        return Result.success(planningService.pendingPlans(UserContext.get()));
    }

    @GetMapping("/plans/{id}")
    public Result<Map<String, Object>> plan(@PathVariable Long id) {
        return Result.success(planningService.planView(UserContext.get(), id));
    }

    @PostMapping("/plans/{id}/confirm")
    public Result<AgentPlan> confirm(@PathVariable Long id) {
        return Result.success(planningService.confirmPlan(UserContext.get(), id));
    }

    @PostMapping("/plans/{id}/reject")
    public Result<AgentPlan> reject(@PathVariable Long id) {
        return Result.success(planningService.rejectPlan(UserContext.get(), id));
    }

    @PostMapping("/subtasks/generate")
    public Result<Map<String, Object>> generateSubtaskDrafts(@RequestBody Map<String, Object> body) {
        Long taskId = Long.valueOf(String.valueOf(body.get("taskId")));
        return Result.success(planningService.generateSubtaskDrafts(UserContext.get(), taskId));
    }

    @PostMapping("/parse-task")
    public Result<Map<String, Object>> parseTask(@RequestBody Map<String, String> body) {
        return Result.success(planningService.parseTask(UserContext.get(), body.get("text")));
    }

    @PostMapping("/daily-advice")
    public Result<Map<String, Object>> dailyAdvice() {
        return Result.success(planningService.dailyAdvice(UserContext.get()));
    }
}
