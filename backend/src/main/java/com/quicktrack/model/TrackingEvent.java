package com.quicktrack.model;

import java.time.Instant;

public record TrackingEvent(
        String status,
        String location,
        String remarks,
        String updatedBy,
        Instant timestamp,
        Double latitude,
        Double longitude) {
    public TrackingEvent(String status, String location, String remarks, String updatedBy, Instant timestamp) {
        this(status, location, remarks, updatedBy, timestamp, null, null);
    }
}
