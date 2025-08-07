package com.railse.hiring.workforcemgmt.service.impl;

import com.railse.hiring.workforcemgmt.common.exception.ResourceNotFoundException;
import com.railse.hiring.workforcemgmt.dto.*;
import com.railse.hiring.workforcemgmt.mapper.ITaskManagementMapper;
import com.railse.hiring.workforcemgmt.model.TaskActivity;
import com.railse.hiring.workforcemgmt.model.TaskComment;
import com.railse.hiring.workforcemgmt.model.TaskManagement;
import com.railse.hiring.workforcemgmt.model.enums.ActivityType;
import com.railse.hiring.workforcemgmt.model.enums.Task;
import com.railse.hiring.workforcemgmt.model.enums.TaskStatus;
import com.railse.hiring.workforcemgmt.service.TaskManagementService;
import org.springframework.stereotype.Service;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import com.railse.hiring.workforcemgmt.model.enums.Priority;
import com.railse.hiring.workforcemgmt.repository.TaskActivityRepository;
import com.railse.hiring.workforcemgmt.repository.TaskCommentRepository;
import com.railse.hiring.workforcemgmt.repository.TaskRepository;

@Service
public class TaskManagementServiceImpl implements TaskManagementService {
    private final TaskRepository taskRepository;
    private final TaskActivityRepository taskActivityRepository;
    private final TaskCommentRepository taskCommentRepository;
    private final ITaskManagementMapper taskMapper;

    public TaskManagementServiceImpl(TaskRepository taskRepository,
                                   TaskActivityRepository taskActivityRepository,
                                   TaskCommentRepository taskCommentRepository,
                                   ITaskManagementMapper taskMapper) {
        this.taskRepository = taskRepository;
        this.taskActivityRepository = taskActivityRepository;
        this.taskCommentRepository = taskCommentRepository;
        this.taskMapper = taskMapper;
    }

    @Override
    public TaskManagementDto findTaskById(Long id) {
        TaskManagement task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + id));
        return taskMapper.modelToDto(task);
    }

    @Override
    public List<TaskManagementDto> createTasks(TaskCreateRequest createRequest) {
        List<TaskManagement> createdTasks = new ArrayList<>();
        for (TaskCreateRequest.RequestItem item : createRequest.getRequests()) {
            TaskManagement newTask = new TaskManagement();
            newTask.setReferenceId(item.getReferenceId());
            newTask.setReferenceType(item.getReferenceType());
            newTask.setTask(item.getTask());
            newTask.setAssigneeId(item.getAssigneeId());
            newTask.setPriority(item.getPriority());
            newTask.setTaskDeadlineTime(item.getTaskDeadlineTime());
            newTask.setStatus(TaskStatus.ASSIGNED);
            newTask.setDescription("New task created.");
            TaskManagement savedTask = taskRepository.save(newTask);
            createdTasks.add(savedTask);
            
            // Feature 3: Log activity for task creation
            logActivity(savedTask.getId(), ActivityType.TASK_CREATED, 
                       "Task created with priority " + item.getPriority(), 
                       item.getAssigneeId(), "System");
        }
        return taskMapper.modelListToDtoList(createdTasks);
    }

    @Override
    public List<TaskManagementDto> updateTasks(UpdateTaskRequest updateRequest) {
        List<TaskManagement> updatedTasks = new ArrayList<>();
        for (UpdateTaskRequest.RequestItem item : updateRequest.getRequests()) {
            TaskManagement task = taskRepository.findById(item.getTaskId())
                    .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + item.getTaskId()));
            if (item.getTaskStatus() != null) {
                task.setStatus(item.getTaskStatus());
            }
            if (item.getDescription() != null) {
                task.setDescription(item.getDescription());
            }
            updatedTasks.add(taskRepository.save(task));
        }
        return taskMapper.modelListToDtoList(updatedTasks);
    }

    @Override
    public String assignByReference(AssignByReferenceRequest request) {
        List<Task> applicableTasks = Task.getTasksByReferenceType(request.getReferenceType());
        List<TaskManagement> existingTasks = taskRepository.findByReferenceIdAndReferenceType(request.getReferenceId(),
                request.getReferenceType());
        for (Task taskType : applicableTasks) {
            List<TaskManagement> tasksOfType = existingTasks.stream()
                    .filter(t -> t.getTask() == taskType && t.getStatus() != TaskStatus.COMPLETED)
                    .collect(Collectors.toList());
            // Fixed Bug #1: Assign one task and cancel the rest
            if (!tasksOfType.isEmpty()) {
                // Assign the first task to the new assignee
                TaskManagement firstTask = tasksOfType.get(0);
                firstTask.setAssigneeId(request.getAssigneeId());
                taskRepository.save(firstTask);
                
                // Cancel the remaining tasks
                for (int i = 1; i < tasksOfType.size(); i++) {
                    TaskManagement taskToCancel = tasksOfType.get(i);
                    taskToCancel.setStatus(TaskStatus.CANCELLED);
                    taskRepository.save(taskToCancel);
                }
            } else {
                // Create a new task if none exist
                TaskManagement newTask = new TaskManagement();
                newTask.setReferenceId(request.getReferenceId());
                newTask.setReferenceType(request.getReferenceType());
                newTask.setTask(taskType);
                newTask.setAssigneeId(request.getAssigneeId());
                newTask.setStatus(TaskStatus.ASSIGNED);
                taskRepository.save(newTask);
            }
        }
        return "Tasks assigned successfully for reference " +
                request.getReferenceId();
    }

    @Override
    public List<TaskManagementDto> fetchTasksByDate(TaskFetchByDateRequest request) {
        List<TaskManagement> tasks = taskRepository.findByAssigneeIdIn(request.getAssigneeIds());
        // Feature 1: Smart Daily Task View - Enhanced date filtering
        List<TaskManagement> filteredTasks = tasks.stream()
                .filter(task -> {
                    // Exclude CANCELLED tasks
                    if (task.getStatus() == TaskStatus.CANCELLED) {
                        return false;
                    }
                    
                    // Feature 1: Include tasks that are still open (not completed) even if they started before the range
                    if (task.getStatus() != TaskStatus.COMPLETED && task.getTaskDeadlineTime() != null) {
                        // Task started within the range
                        boolean startedInRange = (request.getStartDate() == null || task.getTaskDeadlineTime() >= request.getStartDate()) &&
                                               (request.getEndDate() == null || task.getTaskDeadlineTime() <= request.getEndDate());
                        
                        // Task started before the range but is still open
                        boolean startedBeforeButOpen = request.getStartDate() != null && 
                                                     task.getTaskDeadlineTime() < request.getStartDate() &&
                                                     (task.getStatus() == TaskStatus.ASSIGNED || task.getStatus() == TaskStatus.STARTED);
                        
                        return startedInRange || startedBeforeButOpen;
                    }
                    
                    // If no deadline is set, include open tasks when no date filter is specified
                    return (request.getStartDate() == null && request.getEndDate() == null) && 
                           task.getStatus() != TaskStatus.COMPLETED;
                })
                .collect(Collectors.toList());
        return taskMapper.modelListToDtoList(filteredTasks);
    }
        
    // Feature 2: Priority Management
    @Override
    public TaskManagementDto updateTaskPriority(Long taskId, Priority priority) {
        TaskManagement task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        Priority oldPriority = task.getPriority();
        task.setPriority(priority);
        TaskManagement updatedTask = taskRepository.save(task);
        
        // Feature 3: Log activity for priority change
        logActivity(taskId, ActivityType.PRIORITY_CHANGED, 
                   "Priority changed from " + oldPriority + " to " + priority, 
                   null, "System");
        
        return taskMapper.modelToDto(updatedTask);
    }
    
    @Override
    public List<TaskManagementDto> fetchTasksByPriority(Priority priority) {
        List<TaskManagement> allTasks = taskRepository.findAll();
        List<TaskManagement> priorityTasks = allTasks.stream()
                .filter(task -> task.getPriority() == priority)
                .collect(Collectors.toList());
        return taskMapper.modelListToDtoList(priorityTasks);
    }
    
    // Helper method to log task activities
    private void logActivity(Long taskId, ActivityType activityType, String description, Long userId, String userName) {
        TaskActivity activity = new TaskActivity();
        activity.setTaskId(taskId);
        activity.setActivityType(activityType);
        activity.setDescription(description);
        activity.setUserId(userId);
        activity.setUserName(userName);
        taskActivityRepository.save(activity);
    }
    
    // Feature 3: Comments and Activity History
    @Override
    public TaskDetailDto getTaskWithHistory(Long taskId) {
        TaskManagement task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        
        TaskDetailDto taskDetail = new TaskDetailDto();
        TaskManagementDto baseDto = taskMapper.modelToDto(task);
        
        // Copy all fields from base DTO to detail DTO
        taskDetail.setId(baseDto.getId());
        taskDetail.setReferenceId(baseDto.getReferenceId());
        taskDetail.setReferenceType(baseDto.getReferenceType());
        taskDetail.setTask(baseDto.getTask());
        taskDetail.setDescription(baseDto.getDescription());
        taskDetail.setStatus(baseDto.getStatus());
        taskDetail.setAssigneeId(baseDto.getAssigneeId());
        taskDetail.setTaskDeadlineTime(baseDto.getTaskDeadlineTime());
        taskDetail.setPriority(baseDto.getPriority());
        
        // Get activities and comments
        List<TaskActivity> activities = taskActivityRepository.findByTaskId(taskId);
        List<TaskComment> comments = taskCommentRepository.findByTaskId(taskId);
        
        // Convert to DTOs
        taskDetail.setActivities(activities.stream()
                .map(this::convertActivityToDto)
                .collect(Collectors.toList()));
        
        taskDetail.setComments(comments.stream()
                .map(this::convertCommentToDto)
                .collect(Collectors.toList()));
        
        return taskDetail;
    }
    
    @Override
    public TaskCommentDto addTaskComment(Long taskId, TaskCommentRequest request) {
        // Verify task exists
        taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        
        TaskComment comment = new TaskComment();
        comment.setTaskId(taskId);
        comment.setComment(request.getComment());
        comment.setUserId(request.getUserId());
        comment.setUserName(request.getUserName());
        
        TaskComment savedComment = taskCommentRepository.save(comment);
        
        // Log activity
        logActivity(taskId, ActivityType.COMMENT_ADDED, 
                   "Comment added by " + request.getUserName(), 
                   request.getUserId(), request.getUserName());
        
        return convertCommentToDto(savedComment);
    }
    
    private TaskActivityDto convertActivityToDto(TaskActivity activity) {
        TaskActivityDto dto = new TaskActivityDto();
        dto.setId(activity.getId());
        dto.setTaskId(activity.getTaskId());
        dto.setActivityType(activity.getActivityType());
        dto.setDescription(activity.getDescription());
        dto.setUserId(activity.getUserId());
        dto.setUserName(activity.getUserName());
        dto.setTimestamp(activity.getTimestamp());
        return dto;
    }
    
    private TaskCommentDto convertCommentToDto(TaskComment comment) {
        TaskCommentDto dto = new TaskCommentDto();
        dto.setId(comment.getId());
        dto.setTaskId(comment.getTaskId());
        dto.setComment(comment.getComment());
        dto.setUserId(comment.getUserId());
        dto.setUserName(comment.getUserName());
        dto.setTimestamp(comment.getTimestamp());
        return dto;
    }
}
