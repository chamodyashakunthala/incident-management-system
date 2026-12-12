package com.chamodya.incident_management.comment;

import com.chamodya.incident_management.user.UserSummary;

import java.time.LocalDateTime;

public record CommentResponse(
        Long id,
        Long incidentId,
        UserSummary author,
        String content,
        LocalDateTime createdAt
) {
    public static CommentResponse from(Comment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getIncident().getId(),
                UserSummary.from(comment.getAuthor()),
                comment.getContent(),
                comment.getCreatedAt());
    }
}