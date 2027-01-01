package com.quicktrack.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.lang.NonNull;

@Document("parcels")
public class Parcel {
    @Id
    private String id;
    @Indexed(unique = true)
    private String trackingNumber;
    @Indexed
    private String customerId;
    private AddressContact sender;
    private AddressContact receiver;
    private String pickupAddress;
    private String deliveryAddress;
    private GeoPoint pickupPoint;
    private GeoPoint destinationPoint;
    private String description;
    private double weightKg;
    private String parcelType;
    private Double declaredValue;
    @Indexed
    private ParcelStatus status;
    @Indexed
    private String assignedStaffId;
    private Instant createdAt;
    private Instant updatedAt;
    private List<TrackingEvent> trackingHistory = new ArrayList<>();

    @NonNull
    public String getId() {
        return java.util.Objects.requireNonNull(id, "Parcel has not been persisted yet.");
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTrackingNumber() {
        return trackingNumber;
    }

    public void setTrackingNumber(String trackingNumber) {
        this.trackingNumber = trackingNumber;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public AddressContact getSender() {
        return sender;
    }

    public void setSender(AddressContact sender) {
        this.sender = sender;
    }

    public AddressContact getReceiver() {
        return receiver;
    }

    public void setReceiver(AddressContact receiver) {
        this.receiver = receiver;
    }

    public String getPickupAddress() {
        return pickupAddress;
    }

    public void setPickupAddress(String pickupAddress) {
        this.pickupAddress = pickupAddress;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public void setDeliveryAddress(String deliveryAddress) {
        this.deliveryAddress = deliveryAddress;
    }

    public GeoPoint getPickupPoint() {
        return pickupPoint;
    }

    public void setPickupPoint(GeoPoint pickupPoint) {
        this.pickupPoint = pickupPoint;
    }

    public GeoPoint getDestinationPoint() {
        return destinationPoint;
    }

    public void setDestinationPoint(GeoPoint destinationPoint) {
        this.destinationPoint = destinationPoint;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public double getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(double weightKg) {
        this.weightKg = weightKg;
    }

    public String getParcelType() {
        return parcelType;
    }

    public void setParcelType(String parcelType) {
        this.parcelType = parcelType;
    }

    public Double getDeclaredValue() {
        return declaredValue;
    }

    public void setDeclaredValue(Double declaredValue) {
        this.declaredValue = declaredValue;
    }

    public ParcelStatus getStatus() {
        return status;
    }

    public void setStatus(ParcelStatus status) {
        this.status = status;
    }

    public String getAssignedStaffId() {
        return assignedStaffId;
    }

    public void setAssignedStaffId(String assignedStaffId) {
        this.assignedStaffId = assignedStaffId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public List<TrackingEvent> getTrackingHistory() {
        return trackingHistory;
    }

    public void setTrackingHistory(List<TrackingEvent> trackingHistory) {
        this.trackingHistory = trackingHistory;
    }
}
