package com.quicktrack.dto;

import java.time.Instant;

public record PublicTrackingEvent(String status, String location, String remarks, Instant timestamp) {
}
