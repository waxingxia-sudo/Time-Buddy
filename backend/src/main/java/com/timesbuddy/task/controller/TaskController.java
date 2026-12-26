package com.timesbuddy.task.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.timesbuddy.common.Result;
import com.timesbuddy.task.dto.SubtaskRequest;
import com.timesbuddy.task.dto.TaskQuery;
import com.timesbuddy.task.dto.TaskRequest;
import com.timesbuddy.task.entity.Subtask;
import com.timesbuddy.task.entity.Task;
import com.timesbuddy.task.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @GetMapping
    public Result<Page<Task>> page(TaskQuery query) {
        return Result.success(taskService.page(query));
    }

    @GetMapping("/risks")
    public Result<List<Task>> risks(@RequestParam(defaultValue = "40") double threshold) {
        return Result.success(taskService.riskList(threshold));
    }

    @PostMapping
    public Result<Task> create(@Valid @RequestBody TaskRequest req) {
        return Result.success(taskService.create(req));
    }

    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.success(taskService.detail(id));
    }

    @PutMapping("/{id}")
    public Result<Task> update(@PathVariable Long id, @Valid @RequestBody TaskRequest req) {
        return Result.success(taskService.update(id, req));
    }

    @PutMapping("/{id}/status")
    public Result<Task> updateStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return Result.success(taskService.updateStatus(id, body.get("status")));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        taskService.delete(id);
        return Result.success();
    }

    @GetMapping("/{id}/subtasks")
    public Result<List<Subtask>> subtasks(@PathVariable Long id) {
        taskService.getOwned(id);
        return Result.success(taskService.subtasksOf(id));
    }

    @PostMapping("/{id}/subtasks")
    public Result<Subtask> addSubtask(@PathVariable Long id, @Valid @RequestBody SubtaskRequest req) {
        return Result.success(taskService.addSubtask(id, req));
    }

    @PostMapping("/{id}/subtasks/batch")
    public Result<List<Subtask>> saveSubtaskDrafts(@PathVariable Long id,
                                                   @RequestBody List<Map<String, Object>> drafts) {
        return Result.success(taskService.saveSubtaskDrafts(id, drafts));
    }

    @PutMapping("/{id}/subtasks/{subtaskId}")
    public Result<Subtask> updateSubtask(@PathVariable Long id, @PathVariable Long subtaskId,
                                         @RequestBody SubtaskRequest req) {
        return Result.success(taskService.updateSubtask(id, subtaskId, req));
    }

    @DeleteMapping("/{id}/subtasks/{subtaskId}")
    public Result<Void> deleteSubtask(@PathVariable Long id, @PathVariable Long subtaskId) {
        taskService.deleteSubtask(id, subtaskId);
        return Result.success();
    }
}
