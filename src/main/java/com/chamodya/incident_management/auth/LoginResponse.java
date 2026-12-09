package com.chamodya.incident_management.auth;

import com.chamodya.incident_management.user.UserResponse;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        UserResponse user
) {}