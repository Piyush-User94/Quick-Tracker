package com.quicktrack.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import com.quicktrack.config.MongoConnectionConfig;
import com.quicktrack.model.Parcel;
import com.quicktrack.model.ParcelStatus;
import com.quicktrack.model.TrackingEvent;
import com.quicktrack.repository.ParcelRepository;

@DataMongoTest
@Import(MongoConnectionConfig.class)
@EnabledIfEnvironmentVariable(named = "MONGODB_TEST_URI", matches = ".+")
class ParcelMongoRepositoryTest {
    @Autowired
    private ParcelRepository parcels;

    @DynamicPropertySource
    static void mongoTestDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", () -> System.getenv("MONGODB_TEST_URI"));
        registry.add("spring.data.mongodb.auto-index-creation", () -> "true");
    }

    @Test
    void persistsAssignmentsAndEmbeddedTrackingHistoryAndEnforcesUniqueTrackingNumbers() {
        String trackingNumber = "QTTEST" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Parcel parcel = new Parcel();
        parcel.setTrackingNumber(trackingNumber);
        parcel.setCustomerId("mongo-test-customer");
        parcel.setAssignedStaffId("mongo-test-staff");
        parcel.setStatus(ParcelStatus.IN_TRANSIT);
        parcel.setTrackingHistory(new ArrayList<>(List.of(
                new TrackingEvent("IN_TRANSIT", "Test hub", "Mongo history roundtrip", "mongo-test-staff",
                        java.time.Instant.now()))));

        Parcel saved = parcels.save(parcel);
        try {
            Parcel found = parcels.findByTrackingNumberIgnoreCase(trackingNumber.toLowerCase()).orElseThrow();
            assertEquals("mongo-test-staff", found.getAssignedStaffId());
            assertEquals("Mongo history roundtrip", found.getTrackingHistory().get(0).remarks());
            assertTrue(parcels.findByAssignedStaffIdOrderByUpdatedAtDesc("mongo-test-staff").stream()
                    .anyMatch(item -> trackingNumber.equals(item.getTrackingNumber())));
            assertTrue(parcels.countByStatus(ParcelStatus.IN_TRANSIT) >= 1);

            Parcel duplicate = new Parcel();
            duplicate.setTrackingNumber(trackingNumber);
            assertThrows(DuplicateKeyException.class, () -> parcels.save(duplicate));
        } finally {
            parcels.deleteById(saved.getId());
        }
    }
}
