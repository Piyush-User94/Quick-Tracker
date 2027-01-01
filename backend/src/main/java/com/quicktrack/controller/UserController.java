package com.quicktrack.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import com.quicktrack.dto.ProfileUpdateRequest;
import com.quicktrack.dto.UserResponse;
import com.quicktrack.repository.UserRepository;
import com.quicktrack.service.ProfileService;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserRepository users;
    private final ProfileService profiles;

    public UserController(UserRepository users, ProfileService profiles) {
        this.users = users;
        this.profiles = profiles;
    }

    @GetMapping("/me")
    public UserResponse getProfile(@AuthenticationPrincipal UserDetails principal) {
        return profiles.get(users.findByEmail(principal.getUsername()).orElseThrow());
    }

    @PatchMapping("/me")
    public UserResponse updateProfile(@Valid @RequestBody ProfileUpdateRequest request,
            @AuthenticationPrincipal UserDetails principal) {
        return profiles.update(users.findByEmail(principal.getUsername()).orElseThrow(), request);
    }
}
