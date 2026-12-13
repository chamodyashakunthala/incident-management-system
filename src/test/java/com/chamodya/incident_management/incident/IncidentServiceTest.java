package com.chamodya.incident_management.incident;

import com.chamodya.incident_management.activity.ActivityService;
import com.chamodya.incident_management.activity.ActivityType;
import com.chamodya.incident_management.audit.AuditAction;
import com.chamodya.incident_management.audit.AuditService;
import com.chamodya.incident_management.common.BusinessRuleException;
import com.chamodya.incident_management.common.ForbiddenOperationException;
import com.chamodya.incident_management.notification.NotificationEvent;
import com.chamodya.incident_management.user.Role;
import com.chamodya.incident_management.user.User;
import com.chamodya.incident_management.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncidentServiceTest {

    @Mock private IncidentRepository incidentRepository;
    @Mock private UserRepository userRepository;
    @Mock private IncidentAccess incidentAccess;
    @Mock private ActivityService activityService;
    @Mock private AuditService auditService;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks private IncidentService service;

    private User admin;
    private User nimal;
    private User saman;
    private User otherEngineer;

    @BeforeEach
    void setUp() {
        admin = user(1L, "Admin User", "admin@company.com", Role.ADMIN);
        nimal = user(2L, "Nimal Perera", "nimal@company.com", Role.EMPLOYEE);
        saman = user(3L, "Saman Fernando", "support@company.com", Role.SUPPORT_ENGINEER);
        otherEngineer = user(4L, "Other Engineer", "other@company.com", Role.SUPPORT_ENGINEER);
    }

    // ---------- changeStatus ----------

    @Test
    void adminStartsWorkOnAssignedIncident() {
        Incident incident = incident(10L, IncidentStatus.OPEN, nimal, saman);
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(admin));
        when(incidentAccess.getVisibleIncident(10L, admin)).thenReturn(incident);

        IncidentResponse response =
                service.changeStatus(10L, IncidentStatus.IN_PROGRESS, "admin@company.com");

        assertThat(response.status()).isEqualTo(IncidentStatus.IN_PROGRESS);
        assertThat(incident.getResolvedAt()).isNull();
        verify(activityService).record(incident, admin, ActivityType.STATUS_CHANGED,
                "OPEN", "IN_PROGRESS");
    }

    @Test
    void assignedEngineerResolvesAndResolvedAtIsSet() {
        Incident incident = incident(10L, IncidentStatus.IN_PROGRESS, nimal, saman);
        when(userRepository.findByEmail("support@company.com")).thenReturn(Optional.of(saman));
        when(incidentAccess.getVisibleIncident(10L, saman)).thenReturn(incident);

        service.changeStatus(10L, IncidentStatus.RESOLVED, "support@company.com");

        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(incident.getResolvedAt()).isNotNull();
    }

    @Test
    void engineerWhoIsNotAssignedIsRefused() {
        Incident incident = incident(10L, IncidentStatus.OPEN, nimal, saman);
        when(userRepository.findByEmail("other@company.com")).thenReturn(Optional.of(otherEngineer));
        when(incidentAccess.getVisibleIncident(10L, otherEngineer)).thenReturn(incident);

        assertThatThrownBy(() ->
                service.changeStatus(10L, IncidentStatus.IN_PROGRESS, "other@company.com"))
                .isInstanceOf(ForbiddenOperationException.class);

        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.OPEN);
        verifyNoInteractions(activityService, eventPublisher);
    }

    @Test
    void employeeCannotChangeStatusEvenOnOwnIncident() {
        Incident incident = incident(10L, IncidentStatus.RESOLVED, nimal, saman);
        when(userRepository.findByEmail("nimal@company.com")).thenReturn(Optional.of(nimal));
        when(incidentAccess.getVisibleIncident(10L, nimal)).thenReturn(incident);

        assertThatThrownBy(() ->
                service.changeStatus(10L, IncidentStatus.CLOSED, "nimal@company.com"))
                .isInstanceOf(ForbiddenOperationException.class);

        verifyNoInteractions(activityService, eventPublisher);
    }

    @Test
    void illegalMoveIsRejectedAndNothingIsRecorded() {
        Incident incident = incident(10L, IncidentStatus.OPEN, nimal, saman);
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(admin));
        when(incidentAccess.getVisibleIncident(10L, admin)).thenReturn(incident);

        assertThatThrownBy(() ->
                service.changeStatus(10L, IncidentStatus.CLOSED, "admin@company.com"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("OPEN to CLOSED");

        assertThat(incident.getStatus()).isEqualTo(IncidentStatus.OPEN);
        verifyNoInteractions(activityService, eventPublisher);
    }

    @Test
    void cannotStartWorkOnAnUnassignedIncident() {
        Incident incident = incident(10L, IncidentStatus.OPEN, nimal, null);
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(admin));
        when(incidentAccess.getVisibleIncident(10L, admin)).thenReturn(incident);

        assertThatThrownBy(() ->
                service.changeStatus(10L, IncidentStatus.IN_PROGRESS, "admin@company.com"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Assign the incident");

        verifyNoInteractions(activityService, eventPublisher);
    }

    @Test
    void statusEmailGoesToReporterOnlyWhenTheEngineerMadeTheChange() {
        Incident incident = incident(10L, IncidentStatus.IN_PROGRESS, nimal, saman);
        when(userRepository.findByEmail("support@company.com")).thenReturn(Optional.of(saman));
        when(incidentAccess.getVisibleIncident(10L, saman)).thenReturn(incident);

        service.changeStatus(10L, IncidentStatus.RESOLVED, "support@company.com");

        List<NotificationEvent> mails = sentNotifications();
        assertThat(mails).hasSize(1);
        assertThat(mails.get(0).recipients()).containsExactly("nimal@company.com");
    }

    @Test
    void statusEmailGoesToReporterAndEngineerWhenTheAdminMadeTheChange() {
        Incident incident = incident(10L, IncidentStatus.IN_PROGRESS, nimal, saman);
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(admin));
        when(incidentAccess.getVisibleIncident(10L, admin)).thenReturn(incident);

        service.changeStatus(10L, IncidentStatus.RESOLVED, "admin@company.com");

        List<NotificationEvent> mails = sentNotifications();
        assertThat(mails).hasSize(1);
        assertThat(mails.get(0).recipients())
                .containsExactlyInAnyOrder("nimal@company.com", "support@company.com");
    }

    // ---------- assign ----------

    @Test
    void adminAssignsToSupportEngineer() {
        Incident incident = incident(10L, IncidentStatus.OPEN, nimal, null);
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(admin));
        when(incidentRepository.findWithUsersById(10L)).thenReturn(Optional.of(incident));
        when(userRepository.findById(3L)).thenReturn(Optional.of(saman));

        IncidentResponse response = service.assign(10L, 3L, "admin@company.com", "127.0.0.1");

        assertThat(response.assignee().fullName()).isEqualTo("Saman Fernando");
        verify(activityService).record(incident, admin, ActivityType.ASSIGNED,
                null, "Saman Fernando");
        verify(auditService).log(1L, AuditAction.INCIDENT_ASSIGNED, "INCIDENT", 10L,
                "Assigned to support@company.com", "127.0.0.1");
        assertThat(sentNotifications()).hasSize(2);
    }

    @Test
    void cannotAssignToAnEmployee() {
        Incident incident = incident(10L, IncidentStatus.OPEN, nimal, null);
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(admin));
        when(incidentRepository.findWithUsersById(10L)).thenReturn(Optional.of(incident));
        when(userRepository.findById(2L)).thenReturn(Optional.of(nimal));

        assertThatThrownBy(() -> service.assign(10L, 2L, "admin@company.com", "127.0.0.1"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("support engineers");

        assertThat(incident.getAssignee()).isNull();
        verifyNoInteractions(activityService, auditService, eventPublisher);
    }

    @Test
    void cannotAssignAClosedIncident() {
        Incident incident = incident(10L, IncidentStatus.CLOSED, nimal, null);
        when(userRepository.findByEmail("admin@company.com")).thenReturn(Optional.of(admin));
        when(incidentRepository.findWithUsersById(10L)).thenReturn(Optional.of(incident));
        when(userRepository.findById(3L)).thenReturn(Optional.of(saman));

        assertThatThrownBy(() -> service.assign(10L, 3L, "admin@company.com", "127.0.0.1"))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("closed");

        verifyNoInteractions(activityService, auditService, eventPublisher);
    }

    // ---------- helpers ----------

    private List<NotificationEvent> sentNotifications() {
        ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
        verify(eventPublisher, atLeastOnce()).publishEvent(captor.capture());
        return captor.getAllValues().stream()
                .filter(NotificationEvent.class::isInstance)
                .map(NotificationEvent.class::cast)
                .toList();
    }

    private User user(Long id, String fullName, String email, Role role) {
        User user = new User();
        user.setId(id);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setRole(role);
        return user;
    }

    private Incident incident(Long id, IncidentStatus status, User reporter, User assignee) {
        Incident incident = new Incident();
        incident.setId(id);
        incident.setTitle("VPN is not connecting");
        incident.setDescription("Timeout when connecting from home.");
        incident.setPriority(Priority.HIGH);
        incident.setStatus(status);
        incident.setReporter(reporter);
        incident.setAssignee(assignee);
        return incident;
    }
}