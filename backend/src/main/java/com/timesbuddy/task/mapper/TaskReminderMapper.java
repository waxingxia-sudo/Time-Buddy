package com.timesbuddy.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.timesbuddy.task.entity.TaskReminder;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskReminderMapper extends BaseMapper<TaskReminder> {
}
