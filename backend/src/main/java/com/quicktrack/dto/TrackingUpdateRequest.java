package com.quicktrack.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.quicktrack.model.ParcelStatus;

public record TrackingUpdateRequest(
        @NotNull ParcelStatus status,
        @NotBlank @Size(max = 160) String location,
        @Size(max = 500) String remarks,
        @Valid GeoCoordinates coordinates) {
}
