package com.snowCool.serviceImpl;

import com.snowCool.dto.EmailRequest;
import com.snowCool.service.EmailService;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.util.ByteArrayDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailServiceImpl.class);

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailUsername;  // ← This is the missing field!

    @Value("${spring.mail.from:}")
    private String defaultFrom;

    public EmailServiceImpl(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void sendSimpleEmail(EmailRequest request) throws MessagingException {
        log.info("Starting to send email to: {}", request.getTo());

        if (request == null || request.getTo() == null || request.getTo().isEmpty()) {
            log.error("Invalid email request - missing 'to' address");
            throw new IllegalArgumentException("Email 'to' address is required");
        }

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true); // true = multipart

            // Use mailUsername as fallback for From
            String from = (defaultFrom == null || defaultFrom.isBlank()) 
                ? mailUsername 
                : defaultFrom;

            if (from == null || from.isBlank()) {
                log.warn("No valid 'from' address configured - using fallback");
                from = "no-reply@snowcool.com"; // change this to your real domain
            }

            log.info("Sending email from: {}", from);
            helper.setFrom(from);

            helper.setTo(request.getTo().toArray(new String[0]));

            if (request.getCc() != null && !request.getCc().isEmpty()) {
                helper.setCc(request.getCc().toArray(new String[0]));
            }

            if (request.getBcc() != null && !request.getBcc().isEmpty()) {
                helper.setBcc(request.getBcc().toArray(new String[0]));
            }

            helper.setSubject(request.getSubject() != null ? request.getSubject() : "(no subject)");
            helper.setText(request.getBody() != null ? request.getBody() : "");

            // Attachments
            if (request.getAttachments() != null && !request.getAttachments().isEmpty()) {
                log.info("Attaching {} file(s)", request.getAttachments().size());
                for (EmailRequest.Attachment att : request.getAttachments()) {
                    log.info("Attaching file: {} | size: {} bytes", 
                             att.getFileName(), 
                             att.getContent() != null ? att.getContent().length : 0);
                    helper.addAttachment(
                        att.getFileName(),
                        new ByteArrayDataSource(att.getContent(), att.getContentType())
                    );
                }
            } else {
                log.info("No attachments in this email");
            }

            log.info("Sending email now...");
            mailSender.send(mimeMessage);
            log.info("Email successfully sent to: {}", String.join(", ", request.getTo()));

        } catch (MessagingException e) {
            log.error("Failed to send email to {} - subject: {}", 
                      request.getTo(), request.getSubject(), e);
            throw e;
        }
    }
}