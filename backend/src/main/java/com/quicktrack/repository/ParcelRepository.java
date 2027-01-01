package com.quicktrack.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import com.quicktrack.model.Parcel;
import com.quicktrack.model.ParcelStatus;

public interface ParcelRepository extends MongoRepository<Parcel, String> {
    List<Parcel> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    Optional<Parcel> findByTrackingNumberIgnoreCase(String trackingNumber);

    List<Parcel> findByAssignedStaffIdOrderByUpdatedAtDesc(String staffId);

    List<Parcel> findTop10ByOrderByCreatedAtDesc();

    List<Parcel> findAllByOrderByCreatedAtDesc();

    long countByStatus(ParcelStatus status);

    long countByCustomerId(String customerId);

}
