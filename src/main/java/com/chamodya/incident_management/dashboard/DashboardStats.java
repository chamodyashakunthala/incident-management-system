package com.chamodya.incident_management.dashboard;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

public record DashboardStats(
        long totalIncidents,
        long createdToday,
        long unassignedOpen,
        Map<String, Long> byStatus,
        Map<String, Long> byPriority,
        LocalDateTime generatedAt
) implements Serializable {}