package com.quicktrack.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
import com.quicktrack.model.Role;
import com.quicktrack.model.User;
import com.quicktrack.repository.ParcelRepository;
import com.quicktrack.repository.UserRepository;

@SuppressWarnings("null")
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    @Mock
    private ParcelRepository parcels;
    @Mock
    private UserRepository users;
    @Mock
    private ParcelQueryService parcelQueries;
    @InjectMocks
    private AdminService service;

    @Test
    void cannotDemoteLastActiveAdmin() {
        User admin = user("admin-1", Role.ADMIN, true);
        when(users.findById("admin-1")).thenReturn(Optional.of(admin));
        when(users.findAll()).thenReturn(List.of(admin));

        assertThrows(ResponseStatusException.class,
                () -> service.updateRole("admin-1", Role.CUSTOMER, "other-admin"));
        verify(users, never()).save(admin);
    }

    @Test
    void userResponseNeverContainsPasswordHash() {
        User customer = user("customer-1", Role.CUSTOMER, true);
        customer.setPasswordHash("must-not-be-returned");
        when(users.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(customer));

        var response = service.users().get(0);

        assertEquals("customer@example.test", response.email());
        assertEquals(Role.CUSTOMER, response.role());
        assertFalse(java.util.Arrays.stream(response.getClass().getRecordComponents())
                .anyMatch(component -> component.getName().toLowerCase().contains("password")));
    }

    @Test
    void cannotDeactivateOwnAdminAccount() {
        User admin = user("admin-1", Role.ADMIN, true);
        when(users.findById("admin-1")).thenReturn(Optional.of(admin));

        assertThrows(ResponseStatusException.class, () -> service.updateActive("admin-1", false, "admin-1"));
        verify(users, never()).save(admin);
    }

    private User user(String id, Role role, boolean active) {
        User user = new User();
        user.setId(id);
        user.setFullName("Test User");
        user.setEmail("customer@example.test");
        user.setRole(role);
        user.setActive(active);
        user.setCreatedAt(Instant.parse("2027-01-01T10:00:00Z"));
        return user;
    }
}
