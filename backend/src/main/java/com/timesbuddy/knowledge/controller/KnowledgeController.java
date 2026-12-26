package com.timesbuddy.knowledge.controller;

import com.timesbuddy.common.Result;
import com.timesbuddy.knowledge.entity.KnowledgeFile;
import com.timesbuddy.knowledge.service.KnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/knowledge")
@RequiredArgsConstructor
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    @PostMapping("/files")
    public Result<KnowledgeFile> upload(@RequestParam("file") MultipartFile file) {
        return Result.success(knowledgeService.upload(file));
    }

    @GetMapping("/files")
    public Result<List<KnowledgeFile>> files() {
        return Result.success(knowledgeService.files());
    }

    @GetMapping("/files/{id}")
    public Result<Map<String, Object>> detail(@PathVariable Long id) {
        return Result.success(knowledgeService.detail(id));
    }

    @PostMapping("/files/{id}/reparse")
    public Result<Void> reparse(@PathVariable Long id) {
        knowledgeService.reparse(id);
        return Result.success();
    }

    @DeleteMapping("/files/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        knowledgeService.delete(id);
        return Result.success();
    }

    @PostMapping("/qa")
    public Result<Map<String, Object>> qa(@RequestBody Map<String, Object> body) {
        Long fileId = Long.valueOf(String.valueOf(body.get("fileId")));
        String question = String.valueOf(body.getOrDefault("question", ""));
        return Result.success(knowledgeService.qa(fileId, question));
    }
}
