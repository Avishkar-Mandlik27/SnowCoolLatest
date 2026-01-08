package com.snowCool.serviceImpl;

import com.snowCool.dto.EmailRequest;
import com.snowCool.service.EmailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EmailServiceImpl implements EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.from:}")
    private String defaultFrom;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    public EmailServiceImpl(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void sendSimpleEmail(EmailRequest request) throws Exception {
        if (request == null || request.getTo() == null || request.getTo().isEmpty()) {
            throw new IllegalArgumentException("Email 'to' address is required");
        }

        SimpleMailMessage msg = new SimpleMailMessage();
        String from = (defaultFrom == null || defaultFrom.isBlank()) ? mailUsername : defaultFrom;
        if (from != null && !from.isBlank()) msg.setFrom(from);

        List<String> to = request.getTo();
        msg.setTo(to.toArray(new String[0]));
        msg.setSubject(request.getSubject() == null ? "(no subject)" : request.getSubject());
        msg.setText(request.getBody() == null ? "" : request.getBody());

        if (request.getCc() != null && !request.getCc().isEmpty()) {
            msg.setCc(request.getCc().toArray(new String[0]));
        }
        if (request.getBcc() != null && !request.getBcc().isEmpty()) {
            msg.setBcc(request.getBcc().toArray(new String[0]));
        }

        mailSender.send(msg);
    }
}
