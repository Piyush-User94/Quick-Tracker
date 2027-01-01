package com.quicktrack.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import com.quicktrack.dto.AdminParcelResponse;
import com.quicktrack.dto.PageResponse;
import com.quicktrack.dto.UserResponse;
import com.quicktrack.model.Parcel;
import com.quicktrack.model.ParcelStatus;
import com.quicktrack.model.Role;
import com.quicktrack.model.User;
import com.quicktrack.repository.ParcelRepository;
import com.quicktrack.repository.UserRepository;

@Service
public class AdminService {
    private final ParcelRepository parcels;
    private final UserRepository users;
    private final ParcelQueryService parcelQueries;

    public AdminService(ParcelRepository parcels, UserRepository users, ParcelQueryService parcelQueries) {
        this.parcels = parcels;
        this.users = users;
        this.parcelQueries = parcelQueries;
    }

    public Map<String, Object> dashboard() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (ParcelStatus status : ParcelStatus.values())
            counts.put(status.name(), parcels.countByStatus(status));
        return Map.of(
                "totalParcels", parcels.count(),
                "statusCounts", counts,
                "totalCustomers", users.countByRole(Role.CUSTOMER),
                "activeStaff",
                users.findByRoleOrderByFullNameAsc(Role.STAFF).stream().filter(user -> user.isActive()).count(),
                "recentBookings", parcels.findTop10ByOrderByCreatedAtDesc().stream().map(this::toAdminParcel).toList());
    }

    public List<UserResponse> users() {
        return users.findAllByOrderByCreatedAtDesc().stream().map(this::toUserResponse).toList();
    }

    public List<UserResponse> staff() {
        return users.findByRoleOrderByFullNameAsc(Role.STAFF).stream().filter(user -> user.isActive())
                .map(this::toUserResponse).toList();
    }

    public List<AdminParcelResponse> parcels() {
        return parcels.findAllByOrderByCreatedAtDesc().stream().map(this::toAdminParcel).toList();
    }

    public PageResponse<AdminParcelResponse> searchParcels(String term, ParcelStatus status, int page, int size) {
        return searchParcels(term, status, null, null, null, page, size);
    }

    public PageResponse<AdminParcelResponse> searchParcels(String term, ParcelStatus status, String customerId,
            Instant createdFrom, Instant createdBefore, int page, int size) {
        PageResponse<Parcel> found = parcelQueries.search(term, status, customerId, null, createdFrom, createdBefore,
                page, size);
        return new PageResponse<>(found.content().stream().map(this::toAdminParcel).toList(), found.page(),
                found.size(), found.totalElements(), found.totalPages());
    }

    public UserResponse updateRole(@NonNull String userId, Role role, @NonNull String actingAdminId) {
        User user = findUser(userId);
        if (user.getId().equals(actingAdminId) && role != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot remove your own admin role.");
        }
        if (user.getRole() == Role.ADMIN && role != Role.ADMIN && activeAdminCount() <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "At least one active admin account must remain.");
        }
        user.setRole(role);
        return toUserResponse(users.save(user));
    }

    public UserResponse updateActive(@NonNull String userId, boolean active, @NonNull String actingAdminId) {
        User user = findUser(userId);
        if (user.getId().equals(actingAdminId) && !active) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot deactivate your own account.");
        }
        if (user.getRole() == Role.ADMIN && !active && activeAdminCount() <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "At least one active admin account must remain.");
        }
        user.setActive(active);
        return toUserResponse(users.save(user));
    }

    private long activeAdminCount() {
        return users.findAll().stream().filter(user -> user.isActive() && user.getRole() == Role.ADMIN).count();
    }

    private User findUser(@NonNull String id) {
        return users.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
    }

    private UserResponse toUserResponse(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(), user.getRole(),
                user.isActive(), user.getCreatedAt());
    }

    private AdminParcelResponse toAdminParcel(Parcel parcel) {
        String customerName = users.findById(java.util.Objects.requireNonNull(parcel.getCustomerId()))
                .map(user -> user.getFullName()).orElse("Unknown customer");
        String staffName = parcel.getAssignedStaffId() == null ? null
                : users.findById(java.util.Objects.requireNonNull(parcel.getAssignedStaffId()))
                        .map(user -> user.getFullName()).orElse("Unknown staff");
        return new AdminParcelResponse(parcel, customerName, staffName);
    }
}
