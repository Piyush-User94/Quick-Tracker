package com.quicktrack.dto;

import jakarta.validation.constraints.NotNull;

public record ActiveUpdateRequest(@NotNull Boolean active) {
}
