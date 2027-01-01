package com.quicktrack.dto;

import jakarta.validation.constraints.NotNull;
import com.quicktrack.model.Role;

public record RoleUpdateRequest(@NotNull Role role) {
}
