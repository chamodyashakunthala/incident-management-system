package com.chamodya.incident_management.dashboard;

import com.chamodya.incident_management.incident.Incident;
import com.chamodya.incident_management.incident.IncidentStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.LocalDateTime;
import java.util.List;

public interface DashboardRepository extends Repository<Incident, Long> {

    @Query("select new com.chamodya.incident_management.dashboard.StatusCount(i.status, count(i)) "
            + "from Incident i group by i.status")
    List<StatusCount> countByStatus();

    @Query("select new com.chamodya.incident_management.dashboard.PriorityCount(i.priority, count(i)) "
            + "from Incident i group by i.priority")
    List<PriorityCount> countByPriority();

    @Query("select count(i) from Incident i")
    long totalIncidents();

    long countByAssigneeIsNullAndStatus(IncidentStatus status);

    long countByCreatedAtGreaterThanEqual(LocalDateTime since);
}