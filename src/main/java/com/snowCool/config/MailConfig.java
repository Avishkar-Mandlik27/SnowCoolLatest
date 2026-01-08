package com.snowCool.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.util.Properties;

@Configuration
public class MailConfig {

    @Bean
    @ConditionalOnMissingBean(JavaMailSender.class)
    public JavaMailSender javaMailSender(
            @Value("${spring.mail.host:}") String host,
            @Value("${spring.mail.port:0}") int port,
            @Value("${spring.mail.username:}") String username,
            @Value("${spring.mail.password:}") String password,
            @Value("${spring.mail.properties.mail.smtp.auth:false}") boolean smtpAuth,
            @Value("${spring.mail.properties.mail.smtp.starttls.enable:false}") boolean startTls
    ) {
        JavaMailSenderImpl mailSender = new JavaMailSenderImpl();
        if (host != null && !host.isBlank()) {
            mailSender.setHost(host);
            if (port > 0) mailSender.setPort(port);
            if (username != null && !username.isBlank()) mailSender.setUsername(username);
            if (password != null && !password.isBlank()) mailSender.setPassword(password);

            Properties props = mailSender.getJavaMailProperties();
            props.put("mail.smtp.auth", String.valueOf(smtpAuth));
            props.put("mail.smtp.starttls.enable", String.valueOf(startTls));
        } else {
            // No SMTP host configured — leave JavaMailSenderImpl with defaults (bean exists but send will likely fail)
            System.err.println("[MailConfig] No SMTP host configured (spring.mail.host). JavaMailSender created but not configured.");
        }
        return mailSender;
    }
}

