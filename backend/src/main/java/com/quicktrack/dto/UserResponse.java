package com.quicktrack.dto;

import java.time.Instant;
import com.quicktrack.model.Role;

public record UserResponse(String id, String fullName, String email, String phone, Role role, boolean active,
        Instant createdAt) {
}
