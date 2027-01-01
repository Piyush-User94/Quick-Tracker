package com.quicktrack.controller;

import java.util.List;
import java.util.Map;
import java.time.LocalDate;
import java.time.ZoneOffset;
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
import com.quicktrack.dto.ActiveUpdateRequest;
import com.quicktrack.dto.AdminParcelResponse;
import com.quicktrack.dto.AssignStaffRequest;
import com.quicktrack.dto.RoleUpdateRequest;
import com.quicktrack.dto.TrackingUpdateRequest;
import com.quicktrack.dto.UserResponse;
import com.quicktrack.dto.PageResponse;
import com.quicktrack.model.Parcel;
import com.quicktrack.model.ParcelStatus;
import com.quicktrack.model.Role;
import com.quicktrack.repository.UserRepository;
import com.quicktrack.service.AdminService;
import com.quicktrack.service.ParcelService;
import com.quicktrack.service.UserQueryService;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminService admin;
    private final ParcelService parcels;
    private final UserRepository users;
    private final UserQueryService userQueries;

    public AdminController(AdminService admin, ParcelService parcels, UserRepository users,
            UserQueryService userQueries) {
        this.admin = admin;
        this.parcels = parcels;
        this.users = users;
        this.userQueries = userQueries;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return admin.dashboard();
    }

    @GetMapping("/users")
    public List<UserResponse> users() {
        return admin.users();
    }

    @GetMapping("/staff")
    public List<UserResponse> staff() {
        return admin.staff();
    }

    @GetMapping("/parcels")
    public List<AdminParcelResponse> parcels() {
        return admin.parcels();
    }

    @GetMapping("/parcels/search")
    public PageResponse<AdminParcelResponse> searchParcels(@RequestParam(required = false) String q,
            @RequestParam(required = false) ParcelStatus status,
            @RequestParam(required = false) String customerId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST, "From date must not be after to date.");
        }
        return admin.searchParcels(q, status, customerId,
                from == null ? null : from.atStartOfDay().toInstant(ZoneOffset.UTC),
                to == null ? null : to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC), page, size);
    }

    @GetMapping("/users/search")
    public PageResponse<UserResponse> searchUsers(@RequestParam(required = false) String q,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return userQueries.search(q, role, active, page, size);
    }

    @PatchMapping("/parcels/{id}/assign")
    public Parcel assign(@PathVariable @NonNull String id, @Valid @RequestBody AssignStaffRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        var adminUser = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcels.assignStaff(id, request.staffId(), adminUser.getId());
    }

    @PatchMapping("/parcels/{id}/status")
    public Parcel updateStatus(@PathVariable @NonNull String id, @Valid @RequestBody TrackingUpdateRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        var adminUser = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcels.updateStatus(id, request, adminUser.getId(), Role.ADMIN);
    }

    @PatchMapping("/users/{id}/role")
    public UserResponse updateRole(@PathVariable @NonNull String id, @Valid @RequestBody RoleUpdateRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        var adminUser = users.findByEmail(principal.getUsername()).orElseThrow();
        return admin.updateRole(id, request.role(), adminUser.getId());
    }

    @PatchMapping("/users/{id}/active")
    public UserResponse updateActive(@PathVariable @NonNull String id, @Valid @RequestBody ActiveUpdateRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        var adminUser = users.findByEmail(principal.getUsername()).orElseThrow();
        return admin.updateActive(id, request.active(), adminUser.getId());
    }
}
