package com.railse.hiring.workforcemgmt.model;

import lombok.Data;

@Data
public class TaskComment {
    private Long id;
    private Long taskId;
    private String comment;
    private Long userId;
    private String userName;
    private Long timestamp;
    
    public TaskComment() {
        this.timestamp = System.currentTimeMillis();
    }
}
