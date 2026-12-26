package com.dreambank.loanscheduler.controller;

import com.dreambank.loanscheduler.service.DailyEmailService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final DailyEmailService dailyEmailService;

    public NotificationController(DailyEmailService dailyEmailService) {
        this.dailyEmailService = dailyEmailService;
    }

    @PostMapping("/daily")
    public ResponseEntity<DailyEmailService.DailyEmailSummary> sendDailyEmails(
            @RequestParam String slot) {
        return ResponseEntity.ok(dailyEmailService.sendActiveOfferDigest(slot));
    }
}
