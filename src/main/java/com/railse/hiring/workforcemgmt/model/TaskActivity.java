package com.railse.hiring.workforcemgmt.model;

import com.railse.hiring.workforcemgmt.model.enums.ActivityType;
import lombok.Data;

@Data
public class TaskActivity {
    private Long id;
    private Long taskId;
    private ActivityType activityType;
    private String description;
    private Long userId;
    private String userName;
    private Long timestamp;
    
    public TaskActivity() {
        this.timestamp = System.currentTimeMillis();
    }
}
