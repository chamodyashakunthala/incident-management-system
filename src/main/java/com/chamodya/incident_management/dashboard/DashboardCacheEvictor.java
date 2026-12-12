package com.chamodya.incident_management.dashboard;

import com.chamodya.incident_management.incident.IncidentChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class DashboardCacheEvictor {

    private final CacheManager cacheManager;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onIncidentChanged(IncidentChangedEvent event) {
        try {
            Cache cache = cacheManager.getCache(DashboardService.CACHE_NAME);
            if (cache != null) {
                cache.clear();
                log.info("Dashboard cache cleared after change to incident {}", event.incidentId());
            }
        } catch (RuntimeException ex) {
            log.warn("Could not clear the dashboard cache: {}", ex.getMessage());
        }
    }
}