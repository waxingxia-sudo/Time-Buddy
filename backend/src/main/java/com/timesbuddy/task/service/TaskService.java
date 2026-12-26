package com.timesbuddy.task.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.timesbuddy.common.BusinessException;
import com.timesbuddy.common.ResultCode;
import com.timesbuddy.goal.service.GrowthService;
import com.timesbuddy.goal.entity.GrowthRecord;
import com.timesbuddy.security.UserContext;
import com.timesbuddy.task.dto.SubtaskRequest;
import com.timesbuddy.task.dto.TaskQuery;
import com.timesbuddy.task.dto.TaskRequest;
import com.timesbuddy.task.entity.Subtask;
import com.timesbuddy.task.entity.Task;
import com.timesbuddy.task.mapper.SubtaskMapper;
import com.timesbuddy.task.mapper.TaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class TaskService {

    private static final Set<String> TASK_TYPES =
            Set.of("ASSIGNMENT", "EXAM", "COMPETITION", "PROJECT", "PERSONAL");
    private static final Set<String> SUBTASK_STATUSES =
            Set.of(Task.STATUS_TODO, Task.STATUS_IN_PROGRESS, Task.STATUS_COMPLETED, Task.STATUS_CANCELLED);

    private final TaskMapper taskMapper;
    private final SubtaskMapper subtaskMapper;
    private final RiskCalculator riskCalculator;
    private final GrowthService growthService;

    // ---------- 查询 ----------

    public Page<Task> page(TaskQuery q) {
        LambdaQueryWrapper<Task> w = new LambdaQueryWrapper<Task>()
                .eq(Task::getUserId, UserContext.get());
        if (q.getTaskType() != null && !q.getTaskType().isBlank()) {
            w.eq(Task::getTaskType, q.getTaskType());
        }
        if (q.getStatus() != null && !q.getStatus().isBlank()) {
            w.eq(Task::getStatus, q.getStatus());
        }
        if (q.getPriority() != null) {
            w.eq(Task::getPriority, q.getPriority());
        }
        if (q.getProjectId() != null) {
            w.eq(Task::getProjectId, q.getProjectId());
        }
        if (q.getKeyword() != null && !q.getKeyword().isBlank()) {
            w.like(Task::getTitle, q.getKeyword().trim());
        }
        return taskMapper.selectPage(new Page<>(q.getPage(), q.getSize()),
                w.orderByAsc(Task::getDeadline).orderByAsc(Task::getPriority).orderByDesc(Task::getId));
    }

    public Task getOwned(Long id) {
        Task task = taskMapper.selectById(id);
        if (task == null || !task.getUserId().equals(UserContext.get())) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "任务不存在");
        }
        return task;
    }

    public Map<String, Object> detail(Long id) {
        Task task = getOwned(id);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("task", task);
        data.put("subtasks", subtasksOf(id));
        return data;
    }

    public List<Task> riskList(double threshold) {
        Long userId = UserContext.get();
        LocalDateTime now = LocalDateTime.now();
        List<Task> tasks = taskMapper.selectList(new LambdaQueryWrapper<Task>()
                .eq(Task::getUserId, userId)
                .in(Task::getStatus, Task.STATUS_TODO, Task.STATUS_IN_PROGRESS));
        List<Task> result = new ArrayList<>();
        for (Task t : tasks) {
            double r = riskCalculator.calculate(t, now);
            t.setRiskScore(BigDecimal.valueOf(r));
            if (r >= threshold) {
                result.add(t);
            }
        }
        result.sort(Comparator.comparingDouble(t -> -t.getRiskScore().doubleValue()));
        return result;
    }

    // ---------- 任务 CRUD ----------

    @Transactional
    public Task create(TaskRequest req) {
        return create(req, "MANUAL");
    }

    @Transactional
    public Task create(TaskRequest req, String source) {
        Task task = new Task();
        task.setUserId(UserContext.get());
        applyRequest(task, req);
        task.setStatus(req.getStatus() == null ? Task.STATUS_TODO : req.getStatus());
        task.setSource(source);
        task.setRiskScore(BigDecimal.ZERO);
        task.setActualMinutes(req.getActualMinutes() == null ? 0 : req.getActualMinutes());
        if (task.getProgress() == null) {
            task.setProgress(0);
        }
        taskMapper.insert(task);
        recalcRisk(task);
        return task;
    }

    @Transactional
    public Task update(Long id, TaskRequest req) {
        Task task = getOwned(id);
        applyRequest(task, req);
        taskMapper.updateById(task);
        recalcRisk(task);
        return task;
    }

    @Transactional
    public Task updateStatus(Long id, String status) {
        Task task = getOwned(id);
        String from = task.getStatus();
        boolean valid =
                (Task.STATUS_TODO.equals(from) || Task.STATUS_IN_PROGRESS.equals(from))
                        && (Task.STATUS_IN_PROGRESS.equals(status)
                        || Task.STATUS_COMPLETED.equals(status)
                        || Task.STATUS_CANCELLED.equals(status));
        if (!valid) {
            throw new BusinessException("不允许的状态变更：" + from + " -> " + status);
        }
        task.setStatus(status);
        if (Task.STATUS_COMPLETED.equals(status)) {
            task.setProgress(100);
            task.setRiskScore(BigDecimal.ZERO);
        }
        taskMapper.updateById(task);
        if (Task.STATUS_COMPLETED.equals(status)) {
            growthService.addForCurrentUser(GrowthRecord.TYPE_TASK_DONE, task.getId(),
                    GrowthRecord.POINTS_TASK_DONE, "完成任务「" + task.getTitle() + "」");
            if (task.getDeadline() != null && !LocalDateTime.now().isAfter(task.getDeadline())) {
                growthService.addForCurrentUser(GrowthRecord.TYPE_NO_DELAY, task.getId(),
                        GrowthRecord.POINTS_NO_DELAY, "提前完成「" + task.getTitle() + "」，未被 DDL 击败");
            }
        }
        return task;
    }

    @Transactional
    public void delete(Long id) {
        getOwned(id);
        taskMapper.deleteById(id);
    }

    // ---------- 子任务 ----------

    public List<Subtask> subtasksOf(Long taskId) {
        return subtaskMapper.selectList(new LambdaQueryWrapper<Subtask>()
                .eq(Subtask::getTaskId, taskId)
                .orderByAsc(Subtask::getSortOrder).orderByAsc(Subtask::getId));
    }

    @Transactional
    public Subtask addSubtask(Long taskId, SubtaskRequest req) {
        getOwned(taskId);
        Subtask s = new Subtask();
        s.setTaskId(taskId);
        applySubtask(s, req, nextSortOrder(taskId));
        subtaskMapper.insert(s);
        recalcProgress(taskId);
        return s;
    }

    @Transactional
    public Subtask updateSubtask(Long taskId, Long subtaskId, SubtaskRequest req) {
        getOwned(taskId);
        Subtask s = subtaskMapper.selectById(subtaskId);
        if (s == null || !s.getTaskId().equals(taskId)) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "子任务不存在");
        }
        applySubtask(s, req, s.getSortOrder());
        subtaskMapper.updateById(s);
        recalcProgress(taskId);
        return s;
    }

    @Transactional
    public void deleteSubtask(Long taskId, Long subtaskId) {
        getOwned(taskId);
        Subtask s = subtaskMapper.selectById(subtaskId);
        if (s == null || !s.getTaskId().equals(taskId)) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "子任务不存在");
        }
        subtaskMapper.deleteById(subtaskId);
        recalcProgress(taskId);
    }

    /** 批量写入子任务草案（AI 拆解 / 规划方案确认时调用，此时用户已确认） */
    @Transactional
    public List<Subtask> saveSubtaskDrafts(Long taskId, List<Map<String, Object>> drafts) {
        getOwned(taskId);
        int sort = nextSortOrder(taskId);
        List<Subtask> saved = new ArrayList<>();
        for (Map<String, Object> d : drafts) {
            Object title = d.get("title");
            if (title == null || title.toString().isBlank()) {
                continue;
            }
            Subtask s = new Subtask();
            s.setTaskId(taskId);
            s.setTitle(truncate(title.toString(), 200));
            s.setDescription(d.get("description") == null ? null : truncate(d.get("description").toString(), 2000));
            s.setEstimatedMinutes(toInt(d.get("estimatedMinutes")));
            s.setSortOrder(toInt(d.get("sortOrder")) == null ? sort : toInt(d.get("sortOrder")));
            s.setStatus(Task.STATUS_TODO);
            subtaskMapper.insert(s);
            saved.add(s);
            sort++;
        }
        recalcProgress(taskId);
        return saved;
    }

    // ---------- 风险与进度 ----------

    public void recalcRisk(Task task) {
        double r = riskCalculator.calculate(task, LocalDateTime.now());
        task.setRiskScore(BigDecimal.valueOf(r));
        taskMapper.updateById(task);
    }

    @Transactional
    public void recalcProgress(Long taskId) {
        Task task = taskMapper.selectById(taskId);
        if (task == null) {
            return;
        }
        List<Subtask> subs = subtasksOf(taskId);
        if (!subs.isEmpty()) {
            long done = subs.stream().filter(s -> Task.STATUS_COMPLETED.equals(s.getStatus())).count();
            task.setProgress((int) Math.round(done * 100.0 / subs.size()));
        }
        taskMapper.updateById(task);
        recalcRisk(task);
    }

    // ---------- 内部 ----------

    private void applyRequest(Task task, TaskRequest req) {
        if (req.getTitle() != null) {
            task.setTitle(req.getTitle());
        }
        if (req.getDescription() != null) {
            task.setDescription(req.getDescription());
        }
        if (req.getTaskType() != null) {
            if (!TASK_TYPES.contains(req.getTaskType())) {
                throw new BusinessException("任务类型不合法");
            }
            task.setTaskType(req.getTaskType());
        }
        if (req.getPriority() != null) {
            task.setPriority(req.getPriority());
        }
        if (req.getProjectId() != null) {
            task.setProjectId(req.getProjectId());
        }
        if (req.getStartTime() != null) {
            task.setStartTime(req.getStartTime());
        }
        if (req.getDeadline() != null) {
            task.setDeadline(req.getDeadline());
        }
        if (req.getEstimatedMinutes() != null) {
            task.setEstimatedMinutes(req.getEstimatedMinutes());
        }
        if (req.getActualMinutes() != null) {
            task.setActualMinutes(req.getActualMinutes());
        }
        if (req.getProgress() != null) {
            task.setProgress(Math.max(0, Math.min(100, req.getProgress())));
        }
    }

    private void applySubtask(Subtask s, SubtaskRequest req, Integer defaultSort) {
        if (req.getTitle() != null && !req.getTitle().isBlank()) {
            s.setTitle(req.getTitle());
        }
        if (req.getDescription() != null) {
            s.setDescription(req.getDescription());
        }
        if (req.getEstimatedMinutes() != null) {
            s.setEstimatedMinutes(req.getEstimatedMinutes());
        }
        s.setSortOrder(req.getSortOrder() == null ? defaultSort : req.getSortOrder());
        if (req.getStatus() != null) {
            if (!SUBTASK_STATUSES.contains(req.getStatus())) {
                throw new BusinessException("子任务状态不合法");
            }
            s.setStatus(req.getStatus());
        } else if (s.getStatus() == null) {
            s.setStatus(Task.STATUS_TODO);
        }
    }

    private int nextSortOrder(Long taskId) {
        List<Subtask> subs = subtasksOf(taskId);
        return subs.isEmpty() ? 1 : subs.stream().mapToInt(Subtask::getSortOrder).max().orElse(0) + 1;
    }

    private Integer toInt(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(v.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
