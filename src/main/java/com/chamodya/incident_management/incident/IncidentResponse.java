package com.chamodya.incident_management.incident;

import com.chamodya.incident_management.user.UserSummary;

import java.time.LocalDateTime;

public record IncidentResponse(
        Long id,
        String title,
        String description,
        Priority priority,
        IncidentStatus status,
        UserSummary reporter,
        UserSummary assignee,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime resolvedAt
) {
    public static IncidentResponse from(Incident incident) {
        return new IncidentResponse(
                incident.getId(),
                incident.getTitle(),
                incident.getDescription(),
                incident.getPriority(),
                incident.getStatus(),
                UserSummary.from(incident.getReporter()),
                incident.getAssignee() == null ? null : UserSummary.from(incident.getAssignee()),
                incident.getCreatedAt(),
                incident.getUpdatedAt(),
                incident.getResolvedAt());
    }
}