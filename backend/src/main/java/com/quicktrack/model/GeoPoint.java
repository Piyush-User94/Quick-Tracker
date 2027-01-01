package com.quicktrack.model;

public record GeoPoint(String address, Double latitude, Double longitude) {
    public boolean hasCoordinates() {
        return latitude != null && longitude != null;
    }
}
