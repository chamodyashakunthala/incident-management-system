package com.chamodya.incident_management.incident;

import com.chamodya.incident_management.common.BusinessRuleException;
import com.chamodya.incident_management.common.ForbiddenOperationException;
import com.chamodya.incident_management.common.PageResponse;
import com.chamodya.incident_management.common.ResourceNotFoundException;
import com.chamodya.incident_management.user.Role;
import com.chamodya.incident_management.user.User;
import com.chamodya.incident_management.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class IncidentService {

    private static final int MAX_PAGE_SIZE = 100;

    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;

    @Transactional
    public IncidentResponse create(CreateIncidentRequest request, String reporterEmail) {
        User reporter = loadUser(reporterEmail);

        Incident incident = new Incident();
        incident.setTitle(request.title().trim());
        incident.setDescription(request.description().trim());
        incident.setPriority(request.priority());
        incident.setReporter(reporter);

        return IncidentResponse.from(incidentRepository.save(incident));
    }

    @Transactional(readOnly = true)
    public IncidentResponse getById(Long id, String email) {
        User user = loadUser(email);

        Incident incident = incidentRepository.findWithUsersById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + id));

        if (!canView(user, incident)) {
            throw new ResourceNotFoundException("Incident not found: " + id);
        }
        return IncidentResponse.from(incident);
    }

    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> list(String email, int page, int size) {
        User user = loadUser(email);

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<Incident> result = (user.getRole() == Role.EMPLOYEE)
                ? incidentRepository.findByReporterId(user.getId(), pageable)
                : incidentRepository.findAll(pageable);

        return PageResponse.from(result.map(IncidentResponse::from));
    }

    @Transactional
    public IncidentResponse assign(Long incidentId, Long assigneeId) {
        Incident incident = incidentRepository.findWithUsersById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));

        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + assigneeId));

        if (incident.getStatus() == IncidentStatus.CLOSED) {
            throw new BusinessRuleException("A closed incident cannot be assigned");
        }
        if (assignee.getRole() != Role.SUPPORT_ENGINEER || !assignee.isActive()) {
            throw new BusinessRuleException("Incidents can only be assigned to active support engineers");
        }

        incident.setAssignee(assignee);
        return IncidentResponse.from(incident);
    }

    @Transactional
    public IncidentResponse changeStatus(Long incidentId, IncidentStatus target, String actorEmail) {
        User actor = loadUser(actorEmail);

        Incident incident = incidentRepository.findWithUsersById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));

        if (!canView(actor, incident)) {
            throw new ResourceNotFoundException("Incident not found: " + incidentId);
        }
        if (!canChangeStatus(actor, incident)) {
            throw new ForbiddenOperationException(
                    "Only an admin or the assigned support engineer can change the status");
        }

        IncidentStatus current = incident.getStatus();
        if (!current.canMoveTo(target)) {
            throw new BusinessRuleException("Cannot move an incident from " + current + " to " + target);
        }
        if (target == IncidentStatus.IN_PROGRESS && incident.getAssignee() == null) {
            throw new BusinessRuleException("Assign the incident to a support engineer before starting work");
        }

        incident.setStatus(target);
        if (target == IncidentStatus.RESOLVED) {
            incident.setResolvedAt(LocalDateTime.now());
        } else if (target == IncidentStatus.IN_PROGRESS || target == IncidentStatus.OPEN) {
            incident.setResolvedAt(null);
        }

        return IncidentResponse.from(incident);
    }

    private boolean canView(User user, Incident incident) {
        return user.getRole() != Role.EMPLOYEE
                || incident.getReporter().getId().equals(user.getId());
    }

    private boolean canChangeStatus(User user, Incident incident) {
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        return user.getRole() == Role.SUPPORT_ENGINEER
                && incident.getAssignee() != null
                && incident.getAssignee().getId().equals(user.getId());
    }

    private User loadUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}