package com.chamodya.incident_management.dashboard;

import com.chamodya.incident_management.incident.Priority;

public record PriorityCount(Priority priority, Long total) {}