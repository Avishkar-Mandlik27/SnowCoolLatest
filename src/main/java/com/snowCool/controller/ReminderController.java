package com.snowCool.controller;

import com.snowCool.dto.EmailPreview;
import com.snowCool.service.ReminderService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @PostMapping("/api/reminders/send")
    public ResponseEntity<String> sendReminders(@RequestParam String frequency) {
        try {
            reminderService.sendRemindersNow(frequency);
            return ResponseEntity.ok("Reminders triggered for: " + frequency);
        } catch (Exception ex) {
            ex.printStackTrace();
            return ResponseEntity.status(500).body("Failed to send reminders: " + ex.getMessage());
        }
    }

    @GetMapping("/api/reminders/preview")
    public ResponseEntity<EmailPreview> previewReminder(@RequestParam Integer customerId, @RequestParam(defaultValue = "Daily") String frequency) {
        try {
            EmailPreview preview = reminderService.previewReminderForCustomer(customerId, frequency);
            return ResponseEntity.ok(preview);
        } catch (Exception ex) {
            ex.printStackTrace();
            return ResponseEntity.status(400).build();
        }
    }
}
