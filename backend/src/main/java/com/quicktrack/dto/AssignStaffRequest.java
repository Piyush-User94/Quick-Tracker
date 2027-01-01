package com.quicktrack.dto;

import jakarta.validation.constraints.NotBlank;
import org.springframework.lang.NonNull;

public record AssignStaffRequest(@NotBlank @NonNull String staffId) {
}
