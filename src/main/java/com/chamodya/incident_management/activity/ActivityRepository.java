package com.chamodya.incident_management.activity;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ActivityRepository extends JpaRepository<IncidentActivity, Long> {

    @EntityGraph(attributePaths = {"actor"})
    List<IncidentActivity> findByIncidentIdOrderByCreatedAtAsc(Long incidentId);
}