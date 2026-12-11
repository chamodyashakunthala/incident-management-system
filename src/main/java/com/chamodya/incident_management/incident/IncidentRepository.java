package com.chamodya.incident_management.incident;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    @EntityGraph(attributePaths = {"reporter", "assignee"})
    Optional<Incident> findWithUsersById(Long id);

    @EntityGraph(attributePaths = {"reporter", "assignee"})
    Page<Incident> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"reporter", "assignee"})
    Page<Incident> findByReporterId(Long reporterId, Pageable pageable);
}