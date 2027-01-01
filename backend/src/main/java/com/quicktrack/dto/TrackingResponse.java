package com.quicktrack.dto;

import java.time.Instant;
import java.util.List;
import com.quicktrack.model.ParcelStatus;

public record TrackingResponse(
        String trackingNumber,
        ParcelStatus status,
        Instant createdAt,
        List<PublicTrackingEvent> trackingHistory) {
}
