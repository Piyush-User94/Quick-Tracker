package com.quicktrack.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.quicktrack.dto.TrackingResponse;
import com.quicktrack.service.ParcelService;

@RestController
@RequestMapping("/api/tracking")
public class TrackingController {
    private final ParcelService parcelService;

    public TrackingController(ParcelService parcelService) {
        this.parcelService = parcelService;
    }

    @GetMapping("/{trackingNumber}")
    public TrackingResponse track(@PathVariable String trackingNumber) {
        return parcelService.track(trackingNumber);
    }
}
