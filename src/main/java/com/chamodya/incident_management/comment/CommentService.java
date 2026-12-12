package com.chamodya.incident_management.comment;

import com.chamodya.incident_management.activity.ActivityService;
import com.chamodya.incident_management.activity.ActivityType;
import com.chamodya.incident_management.common.BusinessRuleException;
import com.chamodya.incident_management.common.ResourceNotFoundException;
import com.chamodya.incident_management.incident.Incident;
import com.chamodya.incident_management.incident.IncidentAccess;
import com.chamodya.incident_management.incident.IncidentStatus;
import com.chamodya.incident_management.user.User;
import com.chamodya.incident_management.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final IncidentAccess incidentAccess;
    private final ActivityService activityService;

    @Transactional
    public CommentResponse add(Long incidentId, CreateCommentRequest request, String email) {
        User author = loadUser(email);
        Incident incident = incidentAccess.getVisibleIncident(incidentId, author);

        if (incident.getStatus() == IncidentStatus.CLOSED) {
            throw new BusinessRuleException("A closed incident cannot receive new comments");
        }

        Comment comment = new Comment();
        comment.setIncident(incident);
        comment.setAuthor(author);
        comment.setContent(request.content().trim());

        Comment saved = commentRepository.save(comment);
        activityService.record(incident, author, ActivityType.COMMENT_ADDED, null, null);

        return CommentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> list(Long incidentId, String email) {
        User user = loadUser(email);
        incidentAccess.getVisibleIncident(incidentId, user);

        return commentRepository.findByIncidentIdOrderByCreatedAtAsc(incidentId)
                .stream()
                .map(CommentResponse::from)
                .toList();
    }

    private User loadUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}