package com.chamodya.incident_management.incident;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface IncidentRepository
        extends JpaRepository<Incident, Long>, JpaSpecificationExecutor<Incident> {

    @EntityGraph(attributePaths = {"reporter", "assignee"})
    Optional<Incident> findWithUsersById(Long id);

    @EntityGraph(attributePaths = {"reporter", "assignee"})
    Page<Incident> findAll(Specification<Incident> spec, Pageable pageable);
}