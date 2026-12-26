package com.timesbuddy.goal.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.timesbuddy.goal.entity.GrowthRecord;
import com.timesbuddy.goal.mapper.GrowthRecordMapper;
import com.timesbuddy.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class GrowthService {

    private final GrowthRecordMapper growthRecordMapper;

    public void add(Long userId, String recordType, Long relatedId, int points, String description) {
        GrowthRecord record = new GrowthRecord();
        record.setUserId(userId);
        record.setRecordType(recordType);
        record.setRelatedId(relatedId);
        record.setPoints(points);
        record.setDescription(description);
        growthRecordMapper.insert(record);
    }

    /** 供本用户范围内的调用使用（任务完成等场景） */
    public void addForCurrentUser(String recordType, Long relatedId, int points, String description) {
        add(UserContext.get(), recordType, relatedId, points, description);
    }

    public Map<String, Object> summary() {
        Long userId = UserContext.get();
        List<GrowthRecord> all = growthRecordMapper.selectList(
                new LambdaQueryWrapper<GrowthRecord>().eq(GrowthRecord::getUserId, userId));
        int totalPoints = all.stream().mapToInt(GrowthRecord::getPoints).sum();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String type : List.of(GrowthRecord.TYPE_TASK_DONE, GrowthRecord.TYPE_NO_DELAY,
                GrowthRecord.TYPE_GOAL_DONE, GrowthRecord.TYPE_POINT)) {
            counts.put(type, all.stream().filter(r -> type.equals(r.getRecordType())).count());
        }
        List<GrowthRecord> recent = growthRecordMapper.selectList(
                new LambdaQueryWrapper<GrowthRecord>()
                        .eq(GrowthRecord::getUserId, userId)
                        .orderByDesc(GrowthRecord::getId)
                        .last("LIMIT 20"));
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalPoints", totalPoints);
        data.put("totalRecords", all.size());
        data.put("counts", counts);
        data.put("recent", recent);
        return data;
    }

    public List<GrowthRecord> records() {
        return growthRecordMapper.selectList(
                new LambdaQueryWrapper<GrowthRecord>()
                        .eq(GrowthRecord::getUserId, UserContext.get())
                        .orderByDesc(GrowthRecord::getId)
                        .last("LIMIT 200"));
    }
}
