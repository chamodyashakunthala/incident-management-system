package com.chamodya.incident_management.incident;

import org.springframework.data.jpa.domain.Specification;

public final class IncidentSpecs {

    private IncidentSpecs() {}

    public static Specification<Incident> hasStatus(IncidentStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Incident> hasPriority(Priority priority) {
        return (root, query, cb) -> cb.equal(root.get("priority"), priority);
    }

    public static Specification<Incident> hasAssignee(Long assigneeId) {
        return (root, query, cb) -> cb.equal(root.get("assignee").get("id"), assigneeId);
    }

    public static Specification<Incident> hasReporter(Long reporterId) {
        return (root, query, cb) -> cb.equal(root.get("reporter").get("id"), reporterId);
    }

    public static Specification<Incident> matchesKeyword(String keyword) {
        String pattern = "%" + escape(keyword.toLowerCase()) + "%";
        return (root, query, cb) -> cb.or(
                cb.like(cb.lower(root.get("title")), pattern, '\\'),
                cb.like(cb.lower(root.get("description")), pattern, '\\'));
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}