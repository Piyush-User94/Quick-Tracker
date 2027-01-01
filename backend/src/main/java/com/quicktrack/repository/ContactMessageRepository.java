package com.quicktrack.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import com.quicktrack.model.ContactMessage;

public interface ContactMessageRepository extends MongoRepository<ContactMessage, String> {
}
