package com.chamodya.incident_management.audit;

import com.chamodya.incident_management.user.UserSummary;

import java.time.LocalDateTime;

public record AuditLogResponse(
        Long id,
        AuditAction action,
        UserSummary actor,
        String entityType,
        Long entityId,
        String details,
        String ipAddress,
        LocalDateTime createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getAction(),
                log.getActor() == null ? null : UserSummary.from(log.getActor()),
                log.getEntityType(),
                log.getEntityId(),
                log.getDetails(),
                log.getIpAddress(),
                log.getCreatedAt());
    }
}