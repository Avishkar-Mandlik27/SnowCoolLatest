package com.snowCool.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO for sending emails, supporting both basic text emails and attachments.
 */
public class EmailRequest {

    private List<String> to;
    private String subject;
    private String body;
    private List<String> cc;
    private List<String> bcc;

    // Support for attachments (PDFs, images, etc.)
    private List<Attachment> attachments = new ArrayList<>();

    public EmailRequest() {
    }

    // Getters and Setters for basic fields
    public List<String> getTo() {
        return to;
    }

    public void setTo(List<String> to) {
        this.to = to;
    }

    public String getSubject() {
        return subject;
    }

    public void setSubject(String subject) {
        this.subject = subject;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public List<String> getCc() {
        return cc;
    }

    public void setCc(List<String> cc) {
        this.cc = cc;
    }

    public List<String> getBcc() {
        return bcc;
    }

    public void setBcc(List<String> bcc) {
        this.bcc = bcc;
    }

    // Attachments handling
    public List<Attachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<Attachment> attachments) {
        this.attachments = (attachments != null) ? attachments : new ArrayList<>();
    }

    /**
     * Convenience method to add a single attachment
     */
    public void addAttachment(String fileName, byte[] content, String contentType) {
        if (attachments == null) {
            attachments = new ArrayList<>();
        }
        attachments.add(new Attachment(fileName, content, contentType));
    }

    /**
     * Inner class representing an email attachment
     */
    public static class Attachment {
        private String fileName;
        private byte[] content;
        private String contentType;

        public Attachment() {
        }

        public Attachment(String fileName, byte[] content, String contentType) {
            this.fileName = fileName;
            this.content = content;
            this.contentType = contentType;
        }

        public String getFileName() {
            return fileName;
        }

        public void setFileName(String fileName) {
            this.fileName = fileName;
        }

        public byte[] getContent() {
            return content;
        }

        public void setContent(byte[] content) {
            this.content = content;
        }

        public String getContentType() {
            return contentType;
        }

        public void setContentType(String contentType) {
            this.contentType = contentType;
        }
    }
}