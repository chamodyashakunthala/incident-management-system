package com.chamodya.incident_management.auth;

import com.chamodya.incident_management.audit.AuditAction;
import com.chamodya.incident_management.audit.AuditService;
import com.chamodya.incident_management.common.EmailAlreadyExistsException;
import com.chamodya.incident_management.common.InvalidCredentialsException;
import com.chamodya.incident_management.user.Role;
import com.chamodya.incident_management.user.User;
import com.chamodya.incident_management.user.UserRepository;
import com.chamodya.incident_management.user.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    @Transactional
    public UserResponse register(RegisterRequest request, String ipAddress) {
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException(email);
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.EMPLOYEE);

        User saved = userRepository.save(user);
        auditService.log(null, AuditAction.USER_REGISTERED, "USER", saved.getId(),
                "Registered " + email, ipAddress);

        return UserResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request, String ipAddress) {
        String email = request.email().trim().toLowerCase();

        Optional<User> found = userRepository.findByEmail(email);
        if (found.isEmpty()) {
            auditService.log(null, AuditAction.LOGIN_FAILED, "USER", null,
                    "Failed login for " + email, ipAddress);
            throw new InvalidCredentialsException();
        }

        User user = found.get();
        if (!user.isActive()
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            auditService.log(user.getId(), AuditAction.LOGIN_FAILED, "USER", user.getId(),
                    "Failed login for " + email, ipAddress);
            throw new InvalidCredentialsException();
        }

        auditService.log(user.getId(), AuditAction.LOGIN_SUCCESS, "USER", user.getId(),
                "Login " + email, ipAddress);

        String token = jwtService.generateToken(user);
        return new LoginResponse(token, "Bearer",
                jwtService.getExpirationSeconds(), UserResponse.from(user));
    }
}