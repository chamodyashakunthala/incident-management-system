package com.chamodya.incident_management.notification;

import java.util.List;

public record NotificationEvent(List<String> recipients, String subject, String body) {}