package com.timesbuddy.task.service;

import com.timesbuddy.task.entity.Task;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * DDL 风险分数规则算法：R = wU*U + wW*W + wP*P（0-100）。
 * U 紧迫度：剩余预计工作量 / 剩余时间；W 工作量：预计耗时映射；P 未完成度：100-progress。
 * AI 只解释不改分；已完成/已取消任务风险视为 0。
 */
@Component
public class RiskCalculator {

    @Value("${app.risk.weight-urgency:0.40}")
    private double wU;

    @Value("${app.risk.weight-workload:0.35}")
    private double wW;

    @Value("${app.risk.weight-progress:0.25}")
    private double wP;

    /** 无预计耗时时按 60 分钟估计 */
    private static final int DEFAULT_ESTIMATE = 60;

    public double calculate(Task task, LocalDateTime now) {
        if (task.getDeadline() == null
                || Task.STATUS_COMPLETED.equals(task.getStatus())
                || Task.STATUS_CANCELLED.equals(task.getStatus())) {
            return 0;
        }
        long remainMin = Duration.between(now, task.getDeadline()).toMinutes();
        double u;
        if (remainMin <= 0) {
            u = 100;
        } else {
            int est = task.getEstimatedMinutes() == null ? DEFAULT_ESTIMATE : task.getEstimatedMinutes();
            double remainWork = est * (100 - task.getProgress()) / 100.0;
            u = Math.min(100, remainWork / remainMin * 100);
        }
        int estTotal = task.getEstimatedMinutes() == null ? DEFAULT_ESTIMATE : task.getEstimatedMinutes();
        double w = Math.min(100, estTotal / 600.0 * 100);
        double p = 100 - task.getProgress();
        double r = wU * u + wW * w + wP * p;
        return BigDecimal.valueOf(Math.max(0, Math.min(100, r)))
                .setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    public static String level(double risk) {
        if (risk < 40) {
            return "LOW";
        }
        return risk < 70 ? "MIDDLE" : "HIGH";
    }
}
