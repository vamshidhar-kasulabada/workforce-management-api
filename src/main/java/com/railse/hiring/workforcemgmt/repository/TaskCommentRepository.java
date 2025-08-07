package com.railse.hiring.workforcemgmt.repository;

import com.railse.hiring.workforcemgmt.model.TaskComment;
import java.util.List;
import java.util.Optional;

public interface TaskCommentRepository {
    TaskComment save(TaskComment comment);
    Optional<TaskComment> findById(Long id);
    List<TaskComment> findByTaskId(Long taskId);
    List<TaskComment> findAll();
}
