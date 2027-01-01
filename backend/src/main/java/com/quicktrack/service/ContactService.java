package com.quicktrack.service;

import org.springframework.stereotype.Service;
import com.quicktrack.dto.ContactRequest;
import com.quicktrack.model.ContactMessage;
import com.quicktrack.repository.ContactMessageRepository;

@Service
public class ContactService {
    private final ContactMessageRepository messages;

    public ContactService(ContactMessageRepository messages) {
        this.messages = messages;
    }

    public void submit(ContactRequest request) {
        ContactMessage message = new ContactMessage();
        message.setName(request.name().trim());
        message.setEmail(request.email().trim().toLowerCase());
        message.setSubject(request.subject().trim());
        message.setMessage(request.message().trim());
        messages.save(message);
    }
}
