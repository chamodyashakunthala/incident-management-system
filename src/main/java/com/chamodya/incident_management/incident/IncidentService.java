package com.chamodya.incident_management.incident;

import com.chamodya.incident_management.common.ResourceNotFoundException;
import com.chamodya.incident_management.user.User;
import com.chamodya.incident_management.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class IncidentService {

    private final IncidentRepository incidentRepository;
    private final UserRepository userRepository;

    @Transactional
    public IncidentResponse create(CreateIncidentRequest request, String reporterEmail) {
        User reporter = userRepository.findByEmail(reporterEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Incident incident = new Incident();
        incident.setTitle(request.title().trim());
        incident.setDescription(request.description().trim());
        incident.setPriority(request.priority());
        incident.setReporter(reporter);

        return IncidentResponse.from(incidentRepository.save(incident));
    }
}