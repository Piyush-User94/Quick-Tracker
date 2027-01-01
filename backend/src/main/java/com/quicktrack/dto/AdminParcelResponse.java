package com.quicktrack.dto;

import com.quicktrack.model.Parcel;

public record AdminParcelResponse(Parcel parcel, String customerName, String assignedStaffName) {
}
