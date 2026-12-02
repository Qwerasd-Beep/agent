package com.lawagent.auth;

import java.time.Instant;
import java.util.UUID;

public record UserAccount(
        UUID id,
        String username,
        String passwordHash,
        String displayName,
        Role role,
        boolean enabled,
        Instant createdAt,
        Instant updatedAt
) {
    public enum Role {
        USER,
        ADMIN
    }
}
