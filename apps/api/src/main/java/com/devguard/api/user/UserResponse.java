package com.devguard.api.user;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(UUID id, String name, String email, Instant createdAt) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getCreatedAt());
    }

    public static UserResponse from(AppUserPrincipal principal) {
        return new UserResponse(principal.id(), principal.name(), principal.email(), principal.createdAt());
    }
}
