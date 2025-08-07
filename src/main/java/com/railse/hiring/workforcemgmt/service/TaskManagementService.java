package com.railse.hiring.workforcemgmt.service;

import com.railse.hiring.workforcemgmt.dto.*;
import com.railse.hiring.workforcemgmt.model.enums.Priority;
import java.util.List;

public interface TaskManagementService {
    List<TaskManagementDto> createTasks(TaskCreateRequest request);

    List<TaskManagementDto> updateTasks(UpdateTaskRequest request);

    String assignByReference(AssignByReferenceRequest request);

    List<TaskManagementDto> fetchTasksByDate(TaskFetchByDateRequest request);

    TaskManagementDto findTaskById(Long id);
    
    // Feature 2: Priority management
    TaskManagementDto updateTaskPriority(Long taskId, Priority priority);
    
    List<TaskManagementDto> fetchTasksByPriority(Priority priority);
    
    // Feature 3: Comments and Activity History
    TaskDetailDto getTaskWithHistory(Long taskId);
    
    TaskCommentDto addTaskComment(Long taskId, TaskCommentRequest request);
}
