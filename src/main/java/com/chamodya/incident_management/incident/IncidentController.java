package com.chamodya.incident_management.incident;

import com.chamodya.incident_management.common.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/incidents")
@RequiredArgsConstructor
public class IncidentController {

    private final IncidentService incidentService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse create(@Valid @RequestBody CreateIncidentRequest request,
                                   Authentication authentication) {
        return incidentService.create(request, authentication.getName());
    }

    @GetMapping("/{id}")
    public IncidentResponse getById(@PathVariable Long id, Authentication authentication) {
        return incidentService.getById(id, authentication.getName());
    }

    @GetMapping
    public PageResponse<IncidentResponse> search(
            @RequestParam(required = false) IncidentStatus status,
            @RequestParam(required = false) Priority priority,
            @RequestParam(required = false) Long assigneeId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        return incidentService.search(authentication.getName(), status, priority,
                assigneeId, keyword, page, size);
    }

    @PutMapping("/{id}/assignee")
    public IncidentResponse assign(@PathVariable Long id,
                                   @Valid @RequestBody AssignIncidentRequest request,
                                   Authentication authentication,
                                   HttpServletRequest http) {
        return incidentService.assign(id, request.assigneeId(),
                authentication.getName(), http.getRemoteAddr());
    }

    @PatchMapping("/{id}/status")
    public IncidentResponse changeStatus(@PathVariable Long id,
                                         @Valid @RequestBody UpdateStatusRequest request,
                                         Authentication authentication) {
        return incidentService.changeStatus(id, request.status(), authentication.getName());
    }
}