package com.quicktrack.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import com.quicktrack.dto.PublicTrackingEvent;
import com.quicktrack.dto.ParcelCreateRequest;
import com.quicktrack.model.AddressContact;
import com.quicktrack.model.Parcel;
import com.quicktrack.model.ParcelStatus;
import com.quicktrack.model.Role;
import com.quicktrack.model.TrackingEvent;
import com.quicktrack.repository.ParcelRepository;
import com.quicktrack.repository.UserRepository;

@SuppressWarnings("null")
@ExtendWith(MockitoExtension.class)
class ParcelServiceTest {
    @Mock
    private ParcelRepository parcels;

    @Mock
    private UserRepository users;

    @InjectMocks
    private ParcelService service;

    @Test
    void createGeneratesTrackingNumberAndInitialHistory() {
        when(parcels.save(any(Parcel.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var request = new ParcelCreateRequest(
                new AddressContact("Sender", "555-0101", "Pickup Road"),
                new AddressContact("Recipient", "555-0102", "Delivery Lane"),
                "Pickup Road", "Delivery Lane", null, null, "Books", 2.0, "PARCEL", null);

        Parcel parcel = service.create(request, "customer-1");

        assertEquals("customer-1", parcel.getCustomerId());
        assertEquals(ParcelStatus.BOOKED, parcel.getStatus());
        assertEquals(1, parcel.getTrackingHistory().size());
        assertEquals("BOOKED", parcel.getTrackingHistory().get(0).status());
        assertEquals(38, parcel.getTrackingNumber().length());
        verify(parcels).save(any(Parcel.class));
    }

    @Test
    void publicTrackingDoesNotExposeInternalUpdatedByField() {
        Parcel parcel = parcelWithEvent();
        when(parcels.findByTrackingNumberIgnoreCase("qt2027000001")).thenReturn(Optional.of(parcel));

        var response = service.track("qt2027000001");

        assertEquals("QT2027000001", response.trackingNumber());
        assertEquals("ARRIVED_AT_HUB", response.trackingHistory().get(0).status());
        assertFalse(List.of(PublicTrackingEvent.class.getRecordComponents()).stream()
                .anyMatch(component -> component.getName().equals("updatedBy")));
        assertFalse(List.of(PublicTrackingEvent.class.getRecordComponents()).stream()
                .anyMatch(component -> component.getName().equals("latitude")
                        || component.getName().equals("longitude")));
    }

    @Test
    void customerCannotReadAnotherCustomersParcel() {
        when(parcels.findById("parcel-1")).thenReturn(Optional.of(parcelWithEvent()));
        assertThrows(ResponseStatusException.class, () -> service.ownedParcel("parcel-1", "different-customer"));
    }

    @Test
    void ownerAssignedStaffAndAdminCanReadAuthorizedParcel() {
        Parcel parcel = parcelWithEvent();
        parcel.setAssignedStaffId("staff-1");
        when(parcels.findById("parcel-1")).thenReturn(Optional.of(parcel));

        assertEquals(parcel, service.authorizedParcel("parcel-1", "owner-1", Role.CUSTOMER));
        assertEquals(parcel, service.authorizedParcel("parcel-1", "staff-1", Role.STAFF));
        assertEquals(parcel, service.authorizedParcel("parcel-1", "admin-1", Role.ADMIN));
        assertThrows(ResponseStatusException.class,
                () -> service.authorizedParcel("parcel-1", "another-customer", Role.CUSTOMER));
    }

    @Test
    void mapReturnsPickupDestinationAndLastScanOnlyAfterAuthorization() {
        Parcel parcel = parcelWithEvent();
        parcel.setPickupPoint(new com.quicktrack.model.GeoPoint("Pickup", 37.7, -122.4));
        parcel.setDestinationPoint(new com.quicktrack.model.GeoPoint("Destination", 37.8, -122.3));
        parcel.getTrackingHistory().add(new TrackingEvent("ARRIVED_AT_HUB", "Central Hub", "Scanned", "staff-1",
                Instant.parse("2027-01-03T10:00:00Z"), 37.75, -122.35));
        when(parcels.findById("parcel-1")).thenReturn(Optional.of(parcel));

        var map = service.mapFor("parcel-1", "owner-1", Role.CUSTOMER);

        assertEquals(37.7, map.pickup().latitude());
        assertEquals(37.8, map.destination().latitude());
        assertEquals(37.75, map.lastRecordedLocation().latitude());
        assertThrows(ResponseStatusException.class,
                () -> service.mapFor("parcel-1", "unrelated-staff", Role.STAFF));
    }

    @Test
    void statusUpdateAppendsServerTimedTrackingEvent() {
        Parcel parcel = new Parcel();
        parcel.setCustomerId("owner-1");
        parcel.setStatus(ParcelStatus.BOOKED);
        parcel.setTrackingHistory(new java.util.ArrayList<>(List.of(
                new TrackingEvent("BOOKED", "Booking created", "Created", "owner-1",
                        Instant.parse("2027-01-01T10:00:00Z")))));
        when(parcels.findById("parcel-2")).thenReturn(Optional.of(parcel));
        when(parcels.save(any(Parcel.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var update = new com.quicktrack.dto.TrackingUpdateRequest(ParcelStatus.PICKED_UP, "Local depot", "Collected",
                null);

        Parcel updated = service.updateStatus("parcel-2", update, "staff-1", Role.ADMIN);

        assertEquals(ParcelStatus.PICKED_UP, updated.getStatus());
        assertEquals(2, updated.getTrackingHistory().size());
        assertEquals("staff-1", updated.getTrackingHistory().get(1).updatedBy());
        assertEquals("Collected", updated.getTrackingHistory().get(1).remarks());
        assertEquals(updated.getUpdatedAt(), updated.getTrackingHistory().get(1).timestamp());
    }

    @Test
    void rejectsInvalidStatusTransitionWithoutSaving() {
        Parcel parcel = new Parcel();
        parcel.setStatus(ParcelStatus.BOOKED);
        parcel.setTrackingHistory(new java.util.ArrayList<>());
        when(parcels.findById("parcel-3")).thenReturn(Optional.of(parcel));
        var update = new com.quicktrack.dto.TrackingUpdateRequest(ParcelStatus.DELIVERED, "Destination", "", null);

        assertThrows(ResponseStatusException.class,
                () -> service.updateStatus("parcel-3", update, "admin-1", Role.ADMIN));
        verify(parcels, never()).save(any(Parcel.class));
    }

    @Test
    void staffCannotUpdateParcelNotAssignedToThem() {
        Parcel parcel = new Parcel();
        parcel.setStatus(ParcelStatus.BOOKED);
        parcel.setAssignedStaffId("staff-owner");
        when(parcels.findById("parcel-4")).thenReturn(Optional.of(parcel));
        var update = new com.quicktrack.dto.TrackingUpdateRequest(ParcelStatus.PICKED_UP, "Depot", "", null);

        assertThrows(ResponseStatusException.class,
                () -> service.updateStatus("parcel-4", update, "different-staff", Role.STAFF));
        verify(parcels, never()).save(any(Parcel.class));
    }

    private Parcel parcelWithEvent() {
        Parcel parcel = new Parcel();
        parcel.setTrackingNumber("QT2027000001");
        parcel.setCustomerId("owner-1");
        parcel.setStatus(ParcelStatus.ARRIVED_AT_HUB);
        parcel.setCreatedAt(Instant.parse("2027-01-01T10:00:00Z"));
        parcel.setPickupAddress("Pickup Road");
        parcel.setDeliveryAddress("Delivery Lane");
        parcel.setTrackingHistory(
                new java.util.ArrayList<>(List.of(new TrackingEvent("ARRIVED_AT_HUB", "Central Hub", "Scanned",
                        "staff-secret-id", Instant.parse("2027-01-02T10:00:00Z")))));
        return parcel;
    }
}
