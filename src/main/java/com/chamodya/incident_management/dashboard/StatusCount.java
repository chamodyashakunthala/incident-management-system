package com.chamodya.incident_management.dashboard;

import com.chamodya.incident_management.incident.IncidentStatus;

public record StatusCount(IncidentStatus status, Long total) {}