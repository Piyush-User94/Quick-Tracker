package com.quicktrack.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.quicktrack.dto.ContactRequest;
import com.quicktrack.service.ContactService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/contact")
public class ContactController {
    private final ContactService contacts;

    public ContactController(ContactService contacts) {
        this.contacts = contacts;
    }

    @PostMapping
    public Map<String, String> submit(@Valid @RequestBody ContactRequest request) {
        contacts.submit(request);
        return Map.of("message", "Your message was saved. The QuickTrack team can follow up using the email provided.");
    }
}
