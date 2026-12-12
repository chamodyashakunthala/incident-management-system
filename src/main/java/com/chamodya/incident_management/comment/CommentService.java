package com.chamodya.incident_management.comment;

import com.chamodya.incident_management.common.BusinessRuleException;
import com.chamodya.incident_management.common.ResourceNotFoundException;
import com.chamodya.incident_management.incident.Incident;
import com.chamodya.incident_management.incident.IncidentRepository;
import com.chamodya.incident_management.incident.IncidentStatus;
import com.chamodya.incident_management.user.Role;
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
    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;

    @Transactional
    public CommentResponse add(Long incidentId, CreateCommentRequest request, String email) {
        User author = loadUser(email);
        Incident incident = loadVisibleIncident(incidentId, author);

        if (incident.getStatus() == IncidentStatus.CLOSED) {
            throw new BusinessRuleException("A closed incident cannot receive new comments");
        }

        Comment comment = new Comment();
        comment.setIncident(incident);
        comment.setAuthor(author);
        comment.setContent(request.content().trim());

        return CommentResponse.from(commentRepository.save(comment));
    }

    @Transactional(readOnly = true)
    public List<CommentResponse> list(Long incidentId, String email) {
        User user = loadUser(email);
        loadVisibleIncident(incidentId, user);

        return commentRepository.findByIncidentIdOrderByCreatedAtAsc(incidentId)
                .stream()
                .map(CommentResponse::from)
                .toList();
    }

    private Incident loadVisibleIncident(Long incidentId, User user) {
        Incident incident = incidentRepository.findWithUsersById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));

        boolean canView = user.getRole() != Role.EMPLOYEE
                || incident.getReporter().getId().equals(user.getId());
        if (!canView) {
            throw new ResourceNotFoundException("Incident not found: " + incidentId);
        }
        return incident;
    }

    private User loadUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}