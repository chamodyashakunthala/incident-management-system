package com.chamodya.incident_management.incident;

import com.chamodya.incident_management.common.ResourceNotFoundException;
import com.chamodya.incident_management.user.Role;
import com.chamodya.incident_management.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class IncidentAccess {

    private final IncidentRepository incidentRepository;

    public boolean canView(User user, Incident incident) {
        return user.getRole() != Role.EMPLOYEE
                || incident.getReporter().getId().equals(user.getId());
    }

    public Incident getVisibleIncident(Long incidentId, User user) {
        Incident incident = incidentRepository.findWithUsersById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));

        if (!canView(user, incident)) {
            throw new ResourceNotFoundException("Incident not found: " + incidentId);
        }
        return incident;
    }
}