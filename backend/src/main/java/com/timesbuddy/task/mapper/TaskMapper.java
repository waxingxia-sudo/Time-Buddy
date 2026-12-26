package com.timesbuddy.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.timesbuddy.task.entity.Task;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TaskMapper extends BaseMapper<Task> {
}
