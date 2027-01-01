package com.quicktrack.dto;

import java.time.Instant;
import com.quicktrack.model.ParcelStatus;

public record ParcelMapResponse(
        String trackingNumber,
        ParcelStatus status,
        MapLocation pickup,
        MapLocation destination,
        MapLocation lastRecordedLocation,
        Instant lastRecordedAt) {
    public record MapLocation(String label, Double latitude, Double longitude) {
        public boolean hasCoordinates() {
            return latitude != null && longitude != null;
        }
    }
}
