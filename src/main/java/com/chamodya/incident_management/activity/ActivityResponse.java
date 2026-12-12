package com.chamodya.incident_management.activity;

import com.chamodya.incident_management.user.UserSummary;

import java.time.LocalDateTime;

public record ActivityResponse(
        Long id,
        ActivityType type,
        UserSummary actor,
        String oldValue,
        String newValue,
        LocalDateTime createdAt
) {
    public static ActivityResponse from(IncidentActivity activity) {
        return new ActivityResponse(
                activity.getId(),
                activity.getActionType(),
                UserSummary.from(activity.getActor()),
                activity.getOldValue(),
                activity.getNewValue(),
                activity.getCreatedAt());
    }
}