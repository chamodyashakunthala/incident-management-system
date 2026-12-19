package com.chamodya.incident_management.user;

import com.chamodya.incident_management.audit.AuditAction;
import com.chamodya.incident_management.audit.AuditService;
import com.chamodya.incident_management.common.BusinessRuleException;
import com.chamodya.incident_management.common.PageResponse;
import com.chamodya.incident_management.common.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserAdminService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public PageResponse<AdminUserResponse> list(int page, int size, Role role) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize,
                Sort.by(Sort.Direction.ASC, "id"));

        Page<User> users = (role == null)
                ? userRepository.findAll(pageable)
                : userRepository.findByRole(role, pageable);

        return PageResponse.from(users.map(AdminUserResponse::from));
    }

    @Transactional
    public AdminUserResponse changeRole(Long userId, Role newRole, String actorEmail, String ipAddress) {
        User actor = loadByEmail(actorEmail);
        User target = loadById(userId);

        if (actor.getId().equals(target.getId())) {
            throw new BusinessRuleException("You cannot change your own role");
        }

        Role oldRole = target.getRole();
        target.setRole(newRole);

        auditService.log(actor.getId(), AuditAction.USER_ROLE_CHANGED, "USER", target.getId(),
                target.getEmail() + ": " + oldRole + " -> " + newRole, ipAddress);

        return AdminUserResponse.from(target);
    }

    @Transactional
    public AdminUserResponse setActive(Long userId, boolean active, String actorEmail, String ipAddress) {
        User actor = loadByEmail(actorEmail);
        User target = loadById(userId);

        if (actor.getId().equals(target.getId())) {
            throw new BusinessRuleException("You cannot disable or enable your own account");
        }

        target.setActive(active);

        AuditAction action = active ? AuditAction.USER_ACTIVATED : AuditAction.USER_DEACTIVATED;
        auditService.log(actor.getId(), action, "USER", target.getId(), target.getEmail(), ipAddress);

        return AdminUserResponse.from(target);
    }

    private User loadByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private User loadById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }
}