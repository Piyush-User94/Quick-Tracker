package com.quicktrack.controller;

import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.quicktrack.dto.ParcelCreateRequest;
import com.quicktrack.dto.ParcelMapResponse;
import com.quicktrack.dto.PageResponse;
import com.quicktrack.model.Parcel;
import com.quicktrack.model.ParcelStatus;
import com.quicktrack.model.Role;
import com.quicktrack.repository.UserRepository;
import com.quicktrack.service.ParcelService;
import com.quicktrack.service.ParcelQueryService;
import org.springframework.lang.NonNull;

@RestController
@RequestMapping("/api/parcels")
public class ParcelController {
    private final ParcelService parcelService;
    private final UserRepository users;
    private final ParcelQueryService parcelQueries;

    public ParcelController(ParcelService parcelService, UserRepository users, ParcelQueryService parcelQueries) {
        this.parcelService = parcelService;
        this.users = users;
        this.parcelQueries = parcelQueries;
    }

    @PostMapping
    public Parcel create(@Valid @RequestBody ParcelCreateRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        var user = users.findByEmail(principal.getUsername()).orElseThrow();
        if (user.getRole() != Role.CUSTOMER) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.FORBIDDEN, "Only customer accounts can book parcels.");
        }
        return parcelService.create(request, user.getId());
    }

    @GetMapping("/my")
    public List<Parcel> mine(@AuthenticationPrincipal UserDetails principal) {
        var user = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcelService.forCustomer(user.getId());
    }

    @GetMapping("/my/search")
    public PageResponse<Parcel> searchMine(@RequestParam(required = false) String q,
            @RequestParam(required = false) ParcelStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserDetails principal) {
        var user = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcelQueries.search(q, status, user.getId(), null, page, size);
    }

    @GetMapping("/my/summary")
    public Map<String, Object> mySummary(@AuthenticationPrincipal UserDetails principal) {
        var user = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcelQueries.customerSummary(user.getId());
    }

    @GetMapping("/{id}")
    public Parcel byId(@PathVariable @NonNull String id, @AuthenticationPrincipal UserDetails principal) {
        var user = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcelService.authorizedParcel(id, user.getId(), user.getRole());
    }

    @GetMapping("/{id}/map")
    public ParcelMapResponse map(@PathVariable @NonNull String id, @AuthenticationPrincipal UserDetails principal) {
        var user = users.findByEmail(principal.getUsername()).orElseThrow();
        return parcelService.mapFor(id, user.getId(), user.getRole());
    }
}
