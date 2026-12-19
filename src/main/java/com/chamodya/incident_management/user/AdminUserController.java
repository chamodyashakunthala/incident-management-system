package com.chamodya.incident_management.user;

import com.chamodya.incident_management.common.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserAdminService userAdminService;

    @GetMapping
    public PageResponse<AdminUserResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Role role) {
        return userAdminService.list(page, size, role);
    }

    @PatchMapping("/{id}/role")
    public AdminUserResponse changeRole(@PathVariable Long id,
                                        @Valid @RequestBody UpdateRoleRequest request,
                                        Authentication authentication,
                                        HttpServletRequest http) {
        return userAdminService.changeRole(id, request.role(),
                authentication.getName(), http.getRemoteAddr());
    }

    @PatchMapping("/{id}/active")
    public AdminUserResponse setActive(@PathVariable Long id,
                                       @Valid @RequestBody UpdateActiveRequest request,
                                       Authentication authentication,
                                       HttpServletRequest http) {
        return userAdminService.setActive(id, request.active(),
                authentication.getName(), http.getRemoteAddr());
    }
}