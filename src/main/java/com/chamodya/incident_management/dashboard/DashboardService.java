package com.chamodya.incident_management.dashboard;

import com.chamodya.incident_management.incident.IncidentStatus;
import com.chamodya.incident_management.incident.Priority;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardService {

    public static final String CACHE_NAME = "dashboardStats";

    private final DashboardRepository dashboardRepository;

    @Cacheable(cacheNames = CACHE_NAME, key = "'all'")
    @Transactional(readOnly = true)
    public DashboardStats compute() {
        log.info("Computing dashboard stats from the database");

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (IncidentStatus status : IncidentStatus.values()) {
            byStatus.put(status.name(), 0L);
        }
        for (StatusCount row : dashboardRepository.countByStatus()) {
            byStatus.put(row.status().name(), row.total());
        }

        Map<String, Long> byPriority = new LinkedHashMap<>();
        for (Priority priority : Priority.values()) {
            byPriority.put(priority.name(), 0L);
        }
        for (PriorityCount row : dashboardRepository.countByPriority()) {
            byPriority.put(row.priority().name(), row.total());
        }

        long total = dashboardRepository.totalIncidents();
        long today = dashboardRepository.countByCreatedAtGreaterThanEqual(
                LocalDate.now().atStartOfDay());
        long unassignedOpen = dashboardRepository.countByAssigneeIsNullAndStatus(IncidentStatus.OPEN);

        return new DashboardStats(total, today, unassignedOpen,
                byStatus, byPriority, LocalDateTime.now());
    }
}