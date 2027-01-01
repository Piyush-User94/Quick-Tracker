package com.quicktrack.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.quicktrack.model.Role;
import com.quicktrack.model.User;

public interface UserRepository extends MongoRepository<User, String> {
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByRoleOrderByFullNameAsc(Role role);

    List<User> findAllByOrderByCreatedAtDesc();

    long countByRole(Role role);
}
