package com.chamodya.incident_management.activity;

import com.chamodya.incident_management.common.ResourceNotFoundException;
import com.chamodya.incident_management.incident.Incident;
import com.chamodya.incident_management.incident.IncidentAccess;
import com.chamodya.incident_management.user.User;
import com.chamodya.incident_management.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ActivityService {

    private final ActivityRepository activityRepository;
    private final UserRepository userRepository;
    private final IncidentAccess incidentAccess;

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Incident incident, User actor, ActivityType type,
                       String oldValue, String newValue) {
        IncidentActivity activity = new IncidentActivity();
        activity.setIncident(incident);
        activity.setActor(actor);
        activity.setActionType(type);
        activity.setOldValue(oldValue);
        activity.setNewValue(newValue);
        activityRepository.save(activity);
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> list(Long incidentId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        incidentAccess.getVisibleIncident(incidentId, user);

        return activityRepository.findByIncidentIdOrderByCreatedAtAsc(incidentId)
                .stream()
                .map(ActivityResponse::from)
                .toList();
    }
}