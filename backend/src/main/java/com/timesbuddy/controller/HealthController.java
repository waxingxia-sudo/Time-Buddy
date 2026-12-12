package com.timesbuddy.controller;

import com.timesbuddy.common.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/health")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping
    public Result<Map<String, Object>> health() {
        Map<String, Object> data = new HashMap<>();
        data.put("app", "timesbuddy-backend");
        data.put("status", "UP");
        try {
            data.put("db", "UP");
            data.put("dbTime", jdbcTemplate.queryForObject("SELECT NOW()", String.class));
        } catch (Exception e) {
            log.warn("健康检查数据库访问失败", e);
            data.put("db", "DOWN");
            data.put("status", "DEGRADED");
            data.put("dbError", e.getMessage());
        }
        return Result.success(data);
    }
}
