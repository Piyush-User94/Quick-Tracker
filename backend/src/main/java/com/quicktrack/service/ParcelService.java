package com.quicktrack.service;

import java.time.Instant;
import java.time.Year;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.quicktrack.dto.ParcelCreateRequest;
import com.quicktrack.dto.GeoCoordinates;
import com.quicktrack.dto.ParcelMapResponse;
import com.quicktrack.dto.PublicTrackingEvent;
import com.quicktrack.dto.TrackingResponse;
import com.quicktrack.dto.TrackingUpdateRequest;
import com.quicktrack.model.GeoPoint;
import com.quicktrack.model.Parcel;
import com.quicktrack.model.ParcelStatus;
import com.quicktrack.model.Role;
import com.quicktrack.model.TrackingEvent;
import com.quicktrack.repository.ParcelRepository;
import com.quicktrack.repository.UserRepository;

@Service
public class ParcelService {
    private static final Map<ParcelStatus, List<ParcelStatus>> ALLOWED_TRANSITIONS = transitions();
    private final ParcelRepository parcels;
    private final UserRepository users;

    public ParcelService(ParcelRepository parcels, UserRepository users) {
        this.parcels = parcels;
        this.users = users;
    }

    public Parcel create(ParcelCreateRequest request, String customerId) {
        validateCoordinates(request.pickupCoordinates());
        validateCoordinates(request.deliveryCoordinates());
        Instant now = Instant.now();
        Parcel parcel = new Parcel();
        parcel.setCustomerId(customerId);
        parcel.setTrackingNumber(newTrackingNumber());
        parcel.setSender(request.sender());
        parcel.setReceiver(request.receiver());
        parcel.setPickupAddress(request.pickupAddress().trim());
        parcel.setDeliveryAddress(request.deliveryAddress().trim());
        parcel.setPickupPoint(toPoint(request.pickupAddress(), request.pickupCoordinates()));
        parcel.setDestinationPoint(toPoint(request.deliveryAddress(), request.deliveryCoordinates()));
        parcel.setDescription(request.description().trim());
        parcel.setWeightKg(request.weightKg());
        parcel.setParcelType(request.parcelType().trim().toUpperCase(Locale.ROOT));
        parcel.setDeclaredValue(request.declaredValue());
        parcel.setStatus(ParcelStatus.BOOKED);
        parcel.setCreatedAt(now);
        parcel.setUpdatedAt(now);
        parcel.setTrackingHistory(new ArrayList<>(List.of(
                new TrackingEvent("BOOKED", "Booking created", "Parcel booking received.", customerId, now))));
        for (int attempt = 0;; attempt++) {
            try {
                return parcels.save(parcel);
            } catch (DuplicateKeyException exception) {
                if (attempt >= 2)
                    throw exception;
                parcel.setTrackingNumber(newTrackingNumber());
            }
        }
    }

    private static String newTrackingNumber() {
        return "QT" + Year.now().getValue()
                + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
    }

    public List<Parcel> forCustomer(String customerId) {
        return parcels.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    public Parcel ownedParcel(@NonNull String id, String customerId) {
        return authorizedParcel(id, customerId, Role.CUSTOMER);
    }

    public Parcel authorizedParcel(@NonNull String id, String requesterId, Role requesterRole) {
        Parcel parcel = parcels.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcel not found."));
        boolean permitted = requesterRole == Role.ADMIN
                || (requesterRole == Role.CUSTOMER && parcel.getCustomerId().equals(requesterId))
                || (requesterRole == Role.STAFF && requesterId.equals(parcel.getAssignedStaffId()));
        if (!permitted)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access this parcel.");
        return parcel;
    }

    public TrackingResponse track(String trackingNumber) {
        Parcel parcel = parcels.findByTrackingNumberIgnoreCase(trackingNumber.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No parcel found for that tracking number."));
        return trackingResponse(parcel);
    }

    public List<Parcel> assignedTo(String staffId) {
        return parcels.findByAssignedStaffIdOrderByUpdatedAtDesc(staffId);
    }

    public List<Parcel> allParcels() {
        return parcels.findAllByOrderByCreatedAtDesc();
    }

    public Parcel assignStaff(@NonNull String parcelId, @NonNull String staffId, String adminId) {
        var staff = users.findById(staffId)
                .filter(user -> user.isActive() && user.getRole() == Role.STAFF)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Choose an active staff account."));
        Parcel parcel = findParcel(parcelId);
        if (parcel.getStatus() == ParcelStatus.DELIVERED || parcel.getStatus() == ParcelStatus.RETURNED
                || parcel.getStatus() == ParcelStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A completed parcel cannot be assigned.");
        }
        parcel.setAssignedStaffId(staff.getId());
        Instant now = Instant.now();
        parcel.setUpdatedAt(now);
        appendEvent(parcel, new TrackingEvent(parcel.getStatus().name(), "Operations",
                "Assigned to delivery staff.", adminId, now));
        return parcels.save(parcel);
    }

    public Parcel updateStatus(@NonNull String parcelId, TrackingUpdateRequest request, @NonNull String actorId,
            Role actorRole) {
        validateCoordinates(request.coordinates());
        Parcel parcel = findParcel(parcelId);
        if (actorRole == Role.STAFF && !actorId.equals(parcel.getAssignedStaffId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Staff can update only parcels assigned to them.");
        }
        if (actorRole == Role.STAFF && request.status() == ParcelStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only admins can cancel a parcel.");
        }
        if (request.status() == parcel.getStatus()
                || !ALLOWED_TRANSITIONS.getOrDefault(parcel.getStatus(), List.of()).contains(request.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Status transition from " + parcel.getStatus() + " to " + request.status() + " is not allowed.");
        }
        parcel.setStatus(request.status());
        Instant now = Instant.now();
        parcel.setUpdatedAt(now);
        GeoCoordinates coordinates = request.coordinates();
        appendEvent(parcel, new TrackingEvent(request.status().name(), request.location().trim(),
                request.remarks() == null ? "" : request.remarks().trim(), actorId, now,
                coordinates == null ? null : coordinates.latitude(),
                coordinates == null ? null : coordinates.longitude()));
        return parcels.save(parcel);
    }

    public ParcelMapResponse mapFor(@NonNull String parcelId, String requesterId, Role requesterRole) {
        Parcel parcel = findParcel(parcelId);
        boolean permitted = requesterRole == Role.ADMIN
                || parcel.getCustomerId().equals(requesterId)
                || (requesterRole == Role.STAFF && requesterId.equals(parcel.getAssignedStaffId()));
        if (!permitted) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot view this parcel's map.");
        }
        GeoPoint pickup = parcel.getPickupPoint();
        GeoPoint destination = parcel.getDestinationPoint();
        TrackingEvent scan = historyOf(parcel).stream()
                .filter(event -> !"Booking created".equalsIgnoreCase(event.location())
                        && !"Operations".equalsIgnoreCase(event.location()))
                .reduce((first, second) -> second).orElse(null);
        return new ParcelMapResponse(parcel.getTrackingNumber(), parcel.getStatus(),
                toMapLocation(pickup, parcel.getPickupAddress()),
                toMapLocation(destination, parcel.getDeliveryAddress()),
                scan == null ? null
                        : new ParcelMapResponse.MapLocation(scan.location(), scan.latitude(), scan.longitude()),
                scan == null ? null : scan.timestamp());
    }

    private TrackingResponse trackingResponse(Parcel parcel) {
        var publicHistory = historyOf(parcel).stream()
                .map(event -> new PublicTrackingEvent(event.status(), event.location(), event.remarks(),
                        event.timestamp()))
                .toList();
        return new TrackingResponse(parcel.getTrackingNumber(), parcel.getStatus(), parcel.getCreatedAt(),
                publicHistory);
    }

    private Parcel findParcel(@NonNull String id) {
        return parcels.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Parcel not found."));
    }

    private void appendEvent(Parcel parcel, TrackingEvent event) {
        if (parcel.getTrackingHistory() == null) {
            parcel.setTrackingHistory(new ArrayList<>());
        }
        parcel.getTrackingHistory().add(event);
    }

    private List<TrackingEvent> historyOf(Parcel parcel) {
        return parcel.getTrackingHistory() == null ? List.of() : parcel.getTrackingHistory();
    }

    private static GeoPoint toPoint(String address, GeoCoordinates coordinates) {
        return coordinates == null || coordinates.isEmpty()
                ? new GeoPoint(address.trim(), null, null)
                : new GeoPoint(address.trim(), coordinates.latitude(), coordinates.longitude());
    }

    private static void validateCoordinates(GeoCoordinates coordinates) {
        if (coordinates != null && !coordinates.isEmpty() && !coordinates.isComplete()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Latitude and longitude must be provided together.");
        }
    }

    private static ParcelMapResponse.MapLocation toMapLocation(GeoPoint point, String fallbackAddress) {
        if (point == null) {
            return new ParcelMapResponse.MapLocation(fallbackAddress, null, null);
        }
        return new ParcelMapResponse.MapLocation(point.address(), point.latitude(), point.longitude());
    }

    private static Map<ParcelStatus, List<ParcelStatus>> transitions() {
        Map<ParcelStatus, List<ParcelStatus>> allowed = new EnumMap<>(ParcelStatus.class);
        allowed.put(ParcelStatus.BOOKED,
                List.of(ParcelStatus.PICKUP_SCHEDULED, ParcelStatus.PICKED_UP, ParcelStatus.CANCELLED));
        allowed.put(ParcelStatus.PICKUP_SCHEDULED, List.of(ParcelStatus.PICKED_UP, ParcelStatus.CANCELLED));
        allowed.put(ParcelStatus.PICKED_UP, List.of(ParcelStatus.IN_TRANSIT, ParcelStatus.DELIVERY_FAILED));
        allowed.put(ParcelStatus.IN_TRANSIT, List.of(ParcelStatus.ARRIVED_AT_HUB, ParcelStatus.OUT_FOR_DELIVERY,
                ParcelStatus.DELIVERY_FAILED, ParcelStatus.RETURN_IN_TRANSIT));
        allowed.put(ParcelStatus.ARRIVED_AT_HUB, List.of(ParcelStatus.IN_TRANSIT, ParcelStatus.OUT_FOR_DELIVERY,
                ParcelStatus.RETURN_IN_TRANSIT));
        allowed.put(ParcelStatus.OUT_FOR_DELIVERY, List.of(ParcelStatus.DELIVERED, ParcelStatus.DELIVERY_FAILED));
        allowed.put(ParcelStatus.DELIVERY_FAILED, List.of(ParcelStatus.OUT_FOR_DELIVERY, ParcelStatus.RETURN_IN_TRANSIT,
                ParcelStatus.RETURNED));
        allowed.put(ParcelStatus.RETURN_IN_TRANSIT, List.of(ParcelStatus.ARRIVED_AT_HUB, ParcelStatus.RETURNED));
        allowed.put(ParcelStatus.DELIVERED, List.of());
        allowed.put(ParcelStatus.RETURNED, List.of());
        allowed.put(ParcelStatus.CANCELLED, List.of());
        return Map.copyOf(allowed);
    }
}
