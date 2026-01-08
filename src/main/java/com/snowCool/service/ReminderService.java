package com.snowCool.service;

import com.snowCool.dto.EmailPreview;
import com.snowCool.model.Challan;

public interface ReminderService {
    void sendRemindersNow(String frequency) throws Exception;
    EmailPreview previewReminderForCustomer(Integer customerId, String frequency) throws Exception;

    // New: notify customer when a challan is created
    void sendChallanCreatedNotification(Challan challan) throws Exception;
}

