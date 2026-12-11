package com.chamodya.incident_management.user;

public record UserSummary(Long id, String fullName, String email) {

    public static UserSummary from(User user) {
        return new UserSummary(user.getId(), user.getFullName(), user.getEmail());
    }
}