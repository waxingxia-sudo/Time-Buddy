package com.timesbuddy.task.controller;

import com.timesbuddy.common.Result;
import com.timesbuddy.task.service.WorkbenchService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/workbench")
@RequiredArgsConstructor
public class WorkbenchController {

    private final WorkbenchService workbenchService;

    @GetMapping("/today")
    public Result<Map<String, Object>> today() {
        return Result.success(workbenchService.today());
    }
}
