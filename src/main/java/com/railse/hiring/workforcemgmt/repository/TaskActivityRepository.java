package com.railse.hiring.workforcemgmt.repository;

import com.railse.hiring.workforcemgmt.model.TaskActivity;
import java.util.List;
import java.util.Optional;

public interface TaskActivityRepository {
    TaskActivity save(TaskActivity activity);
    Optional<TaskActivity> findById(Long id);
    List<TaskActivity> findByTaskId(Long taskId);
    List<TaskActivity> findAll();
}
