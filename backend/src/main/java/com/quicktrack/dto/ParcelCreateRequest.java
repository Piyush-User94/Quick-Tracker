package com.quicktrack.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import com.quicktrack.model.AddressContact;

public record ParcelCreateRequest(
        @NotNull @Valid AddressContact sender,
        @NotNull @Valid AddressContact receiver,
        @NotBlank @Size(max = 300) String pickupAddress,
        @NotBlank @Size(max = 300) String deliveryAddress,
        @Valid GeoCoordinates pickupCoordinates,
        @Valid GeoCoordinates deliveryCoordinates,
        @NotBlank @Size(max = 500) String description,
        @Positive @DecimalMax("100.0") double weightKg,
        @NotBlank @Pattern(regexp = "(?i)^(PARCEL|DOCUMENT|FRAGILE|OTHER)$") String parcelType,
        @DecimalMin("0.0") Double declaredValue) {
}
