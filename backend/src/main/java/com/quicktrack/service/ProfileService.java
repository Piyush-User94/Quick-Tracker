package com.quicktrack.service;

import org.springframework.stereotype.Service;
import com.quicktrack.dto.ProfileUpdateRequest;
import com.quicktrack.dto.UserResponse;
import com.quicktrack.model.User;
import com.quicktrack.repository.UserRepository;

@Service
public class ProfileService {
    private final UserRepository users;

    public ProfileService(UserRepository users) {
        this.users = users;
    }

    public UserResponse get(User user) {
        return toResponse(user);
    }

    public UserResponse update(User user, ProfileUpdateRequest request) {
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone().trim());
        return toResponse(users.save(user));
    }

    private UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getPhone(), user.getRole(),
                user.isActive(), user.getCreatedAt());
    }
}
