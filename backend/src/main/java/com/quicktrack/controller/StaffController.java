package com.quicktrack.controller;

import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.lang.NonNull;
import jakarta.validation.Valid;
import com.quicktrack.dto.TrackingUpdateRequest;
import com.quicktrack.dto.PageResponse;
import com.quicktrack.model.Parcel;
import com.quicktrack.model.ParcelStatus;
import com.quicktrack.model.Role;
import com.quicktrack.repository.UserRepository;
import com.quicktrack.service.ParcelService;
import com.quicktrack.service.ParcelQueryService;

@RestController
@RequestMapping("/api/staff")
public class StaffController {
    private final ParcelService parcels;
    private final UserRepository users;
    private final ParcelQueryService parcelQueries;

    public StaffController(ParcelService parcels, UserRepository users, ParcelQueryService parcelQueries) {
        this.parcels = parcels;
        this.users = users;
        this.parcelQueries = parcelQueries;
    }

    @GetMapping("/parcels")
    public List<Parcel> assignedParcels(@AuthenticationPrincipal UserDetails principal) {
        var staff = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcels.assignedTo(staff.getId());
    }

    @GetMapping("/parcels/search")
    public PageResponse<Parcel> searchAssigned(@RequestParam(required = false) String q,
            @RequestParam(required = false) ParcelStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetails principal) {
        var staff = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcelQueries.search(q, status, null, staff.getId(), page, size);
    }

    @PatchMapping("/parcels/{id}/status")
    public Parcel updateStatus(@PathVariable @NonNull String id, @Valid @RequestBody TrackingUpdateRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        var staff = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcels.updateStatus(id, request, staff.getId(), Role.STAFF);
    }
}
