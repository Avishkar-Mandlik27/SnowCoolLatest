package com.snowCool.service;

import com.snowCool.dto.EmailRequest;

public interface EmailService {
    void sendSimpleEmail(EmailRequest request) throws Exception;
}

