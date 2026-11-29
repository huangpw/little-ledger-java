package com.hpwtop.modules.task.service.impl;

import com.hpwtop.core.base.BaseServiceImpl;
import com.hpwtop.modules.task.entity.TaskLogEntity;
import com.hpwtop.modules.task.mapper.TaskLogMapper;
import com.hpwtop.modules.task.service.TaskInfoLogService;
import org.springframework.stereotype.Service;

@Service
public class TaskInfoLogServiceImpl extends BaseServiceImpl<TaskLogMapper, TaskLogEntity>
        implements TaskInfoLogService {
}
