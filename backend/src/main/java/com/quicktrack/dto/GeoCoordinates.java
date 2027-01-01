package com.quicktrack.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

public record GeoCoordinates(
        @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude) {
    public boolean isComplete() {
        return latitude != null && longitude != null;
    }

    public boolean isEmpty() {
        return latitude == null && longitude == null;
    }
}
