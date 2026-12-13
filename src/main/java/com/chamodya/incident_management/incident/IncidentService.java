package com.chamodya.incident_management.incident;

import com.chamodya.incident_management.activity.ActivityService;
import com.chamodya.incident_management.activity.ActivityType;
import com.chamodya.incident_management.audit.AuditAction;
import com.chamodya.incident_management.audit.AuditService;
import com.chamodya.incident_management.common.BusinessRuleException;
import com.chamodya.incident_management.common.ForbiddenOperationException;
import com.chamodya.incident_management.common.PageResponse;
import com.chamodya.incident_management.common.ResourceNotFoundException;
import com.chamodya.incident_management.notification.NotificationEvent;
import com.chamodya.incident_management.user.Role;
import com.chamodya.incident_management.user.User;
import com.chamodya.incident_management.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class IncidentService {

    private static final int MAX_PAGE_SIZE = 100;

    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;
    private final IncidentAccess incidentAccess;
    private final ActivityService activityService;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public IncidentResponse create(CreateIncidentRequest request, String reporterEmail) {
        User reporter = loadUser(reporterEmail);

        Incident incident = new Incident();
        incident.setTitle(request.title().trim());
        incident.setDescription(request.description().trim());
        incident.setPriority(request.priority());
        incident.setReporter(reporter);

        Incident saved = incidentRepository.save(incident);
        activityService.record(saved, reporter, ActivityType.INCIDENT_CREATED,
                null, saved.getPriority().name());
        eventPublisher.publishEvent(new IncidentChangedEvent(saved.getId()));
        eventPublisher.publishEvent(new NotificationEvent(
                List.of(reporter.getEmail()),
                "Incident #" + saved.getId() + " received",
                "Hello " + reporter.getFullName() + ",\n\n"
                        + "We received your incident: " + saved.getTitle() + "\n"
                        + "Priority: " + saved.getPriority() + "\n"
                        + "Status: OPEN\n\n"
                        + "The support team will look at it soon."));

        return IncidentResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public IncidentResponse getById(Long id, String email) {
        User user = loadUser(email);
        return IncidentResponse.from(incidentAccess.getVisibleIncident(id, user));
    }

    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> search(String email, IncidentStatus status,
                                                 Priority priority, Long assigneeId,
                                                 String keyword, int page, int size) {
        User user = loadUser(email);

        List<Specification<Incident>> conditions = new ArrayList<>();
        if (status != null) {
            conditions.add(IncidentSpecs.hasStatus(status));
        }
        if (priority != null) {
            conditions.add(IncidentSpecs.hasPriority(priority));
        }
        if (assigneeId != null) {
            conditions.add(IncidentSpecs.hasAssignee(assigneeId));
        }
        if (keyword != null && !keyword.isBlank()) {
            conditions.add(IncidentSpecs.matchesKeyword(keyword.trim()));
        }
        if (user.getRole() == Role.EMPLOYEE) {
            conditions.add(IncidentSpecs.hasReporter(user.getId()));
        }

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<Incident> result = incidentRepository.findAll(Specification.allOf(conditions), pageable);
        return PageResponse.from(result.map(IncidentResponse::from));
    }

    @Transactional
    public IncidentResponse assign(Long incidentId, Long assigneeId,
                                   String actorEmail, String ipAddress) {
        User actor = loadUser(actorEmail);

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

        String previous = incident.getAssignee() == null ? null : incident.getAssignee().getFullName();
        incident.setAssignee(assignee);
        activityService.record(incident, actor, ActivityType.ASSIGNED, previous, assignee.getFullName());
        auditService.log(actor.getId(), AuditAction.INCIDENT_ASSIGNED, "INCIDENT", incidentId,
                "Assigned to " + assignee.getEmail(), ipAddress);
        eventPublisher.publishEvent(new IncidentChangedEvent(incidentId));

        User reporter = incident.getReporter();
        if (!reporter.getId().equals(assignee.getId())) {
            eventPublisher.publishEvent(new NotificationEvent(
                    List.of(reporter.getEmail()),
                    "Incident #" + incidentId + " assigned",
                    "Hello " + reporter.getFullName() + ",\n\n"
                            + "Your incident \"" + incident.getTitle() + "\" was assigned to "
                            + assignee.getFullName() + "."));
        }
        eventPublisher.publishEvent(new NotificationEvent(
                List.of(assignee.getEmail()),
                "Incident #" + incidentId + " assigned to you",
                "Hello " + assignee.getFullName() + ",\n\n"
                        + "Incident #" + incidentId + " was assigned to you:\n"
                        + incident.getTitle() + "\n"
                        + "Priority: " + incident.getPriority()));

        return IncidentResponse.from(incident);
    }

    @Transactional
    public IncidentResponse changeStatus(Long incidentId, IncidentStatus target, String actorEmail) {
        User actor = loadUser(actorEmail);
        Incident incident = incidentAccess.getVisibleIncident(incidentId, actor);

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
        activityService.record(incident, actor, ActivityType.STATUS_CHANGED,
                current.name(), target.name());
        eventPublisher.publishEvent(new IncidentChangedEvent(incidentId));

        Set<String> recipients = new LinkedHashSet<>();
        recipients.add(incident.getReporter().getEmail());
        if (incident.getAssignee() != null) {
            recipients.add(incident.getAssignee().getEmail());
        }
        recipients.remove(actor.getEmail());
        if (!recipients.isEmpty()) {
            eventPublisher.publishEvent(new NotificationEvent(
                    List.copyOf(recipients),
                    "Incident #" + incidentId + " is now " + target,
                    "The status of incident #" + incidentId + " (" + incident.getTitle() + ")\n"
                            + "changed from " + current + " to " + target + "\n"
                            + "by " + actor.getFullName() + "."));
        }

        return IncidentResponse.from(incident);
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