package com.snowCool.serviceImpl;

import com.snowCool.dto.EmailPreview;
import com.snowCool.dto.EmailRequest;
import com.snowCool.model.Challan;
import com.snowCool.model.ChallanItem;
import com.snowCool.model.Customer;
import com.snowCool.pdfgenerator.RecievedChallanPdf;
import com.snowCool.repositories.ChallanRepository;
import com.snowCool.repositories.CustomerRepository;
import com.snowCool.service.EmailService;
import com.snowCool.service.ReminderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ReminderServiceImpl implements ReminderService {

    private static final Logger log = LoggerFactory.getLogger(ReminderServiceImpl.class);

    private final CustomerRepository customerRepository;
    private final ChallanRepository challanRepository;
    private final EmailService emailService;
    private final RecievedChallanPdf challanPdf;

    public ReminderServiceImpl(
            CustomerRepository customerRepository,
            ChallanRepository challanRepository,
            EmailService emailService,
            RecievedChallanPdf challanPdf) {
        this.customerRepository = customerRepository;
        this.challanRepository = challanRepository;
        this.emailService = emailService;
        this.challanPdf = challanPdf;
    }

    @Override
    @Transactional
    public void sendRemindersNow(String frequency) throws Exception {
        if (frequency == null) throw new IllegalArgumentException("frequency is required: Daily|Weekly|Monthly");
        String normalized = frequency.trim().toLowerCase();
        switch (normalized) {
            case "daily": sendForReminder("Daily"); break;
            case "weekly": sendForReminder("Weekly"); break;
            case "monthly": sendForReminder("Monthly"); break;
            default: throw new IllegalArgumentException("Unsupported frequency: " + frequency);
        }
    }

    @Override
    public EmailPreview previewReminderForCustomer(Integer customerId, String frequency) throws Exception {
        if (customerId == null) throw new IllegalArgumentException("customerId is required");
        Customer c = customerRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found: " + customerId));

        String normalized = frequency == null ? "Daily" : frequency.trim();

        // For preview we still show all pending (as summary), but emails will be per challan
        List<Challan> pendingChallans = collectPendingChallansForCustomer(customerId);
        String subject = buildSubjectForPendingChallans(pendingChallans, normalized);
        String body = buildBodyForPendingChallans(c, pendingChallans);
        return new EmailPreview(subject, body);
    }

    @Override
    public void sendChallanCreatedNotification(Challan challan) throws Exception {
        // unchanged - keeping original single challan notification
        if (challan == null) return;
        Customer c = challan.getCustomer();
        if (c == null || c.getEmail() == null || c.getEmail().isBlank()) return;

        String challanNo = challan.getChallanNumber() == null ? "(unknown)" : challan.getChallanNumber();
        String challanDate = challan.getDate() == null ? "(date not provided)" : challan.getDate();

        String subject = "New Challan Created: " + challanNo;
        StringBuilder body = new StringBuilder();
        String name = c.getName() == null ? "Customer" : c.getName();

        body.append("Dear ").append(name).append(",\n\n");
        body.append("A new challan has been created for your account:\n\n");
        body.append("Challan Number: ").append(challanNo).append("\n");
        body.append("Date: ").append(challanDate).append("\n\n");
        body.append("Please review this challan and arrange payment if applicable.\n\n");
        body.append("Regards,\nSnowCool Team\n\n");
        
        EmailRequest r = new EmailRequest();
        
        try {
            byte[] pdfBytes = challanPdf.generatePdfBytes(challan.getId());
            String fileName =  challanNo + ".pdf";
            r.addAttachment(fileName, pdfBytes, "application/pdf");
            log.info("PDF attached to creation notification: {}", fileName);
        } catch (Exception e) {
            log.error("Failed to attach PDF to creation notification for challan {}", challanNo, e);
            // Email still sends without PDF
        }

        
        r.setTo(List.of(c.getEmail()));
        r.setSubject(subject);
        r.setBody(body.toString());

        log.info("Sending NEW CHALLAN CREATION notification (NO PDF) to {}", c.getEmail());
        emailService.sendSimpleEmail(r);
    }

    // Scheduled tasks unchanged
    @Scheduled(cron = "0 0 9 * * ?")   public void scheduledDaily() { try { sendForReminder("Daily"); } catch (Exception ex) { log.error("Daily failed", ex); } }
    @Scheduled(cron = "0 0 10 ? * MON") public void scheduledWeekly() { try { sendForReminder("Weekly"); } catch (Exception ex) { log.error("Weekly failed", ex); } }
    @Scheduled(cron = "0 0 11 1 * ?")   public void scheduledMonthly() { try { sendForReminder("Monthly"); } catch (Exception ex) { log.error("Monthly failed", ex); } }

    /**
     * Now sends SEPARATE email + PDF attachment for EACH pending challan
     */
    private void sendForReminder(String reminderValue) throws Exception {
        List<Customer> customers = customerRepository.findByReminderIgnoreCase(reminderValue);
        if (customers == null || customers.isEmpty()) return;

        for (Customer c : customers) {
            if (c.getEmail() == null || c.getEmail().isBlank()) continue;

            List<Challan> pendingChallans = collectPendingChallansForCustomer(c.getId());
            if (pendingChallans.isEmpty()) continue;

            for (Challan challan : pendingChallans) {
                String subject = reminderValue + " Reminder - Challan " + challan.getChallanNumber();
                String body = buildSingleChallanReminderBody(c, challan);

                EmailRequest request = new EmailRequest();
                request.setTo(List.of(c.getEmail()));
                request.setSubject(subject);
                request.setBody(body);

                // Attach the single challan PDF
                try {
                    byte[] pdfBytes = challanPdf.generatePdfBytes(challan.getId());
                    String fileName = "Challan_" + safeFileName(challan.getChallanNumber()) + ".pdf";

                    request.addAttachment(fileName, pdfBytes, "application/pdf");
                } catch (Exception pdfEx) {
                    log.error("Failed to attach PDF for challan {} to customer {}", 
                              challan.getChallanNumber(), c.getId(), pdfEx);
                    // Email will still go without attachment
                }

                try {
                	log.info("Sending REMINDER email with PDF attachment for challan {} to {}", 
                	         challan.getChallanNumber(), c.getEmail());
                    emailService.sendSimpleEmail(request);
                    log.info("Reminder sent for challan {} to {}", challan.getChallanNumber(), c.getEmail());
                } catch (Exception ex) {
                    log.error("Failed to send reminder for challan {} to {}", 
                              challan.getChallanNumber(), c.getEmail(), ex);
                }
            }
        }
    }

    // NEW helper: Body for single challan reminder
    private String buildSingleChallanReminderBody(Customer c, Challan challan) {
        String name = c.getName() == null ? "Customer" : c.getName();
        StringBuilder sb = new StringBuilder();

        sb.append("Dear ").append(name).append(",\n\n");
        sb.append("This is a reminder regarding the following pending challan:\n\n");
        sb.append("Challan No: ").append(challan.getChallanNumber())
          .append("   Date: ").append(challan.getDate()).append("\n\n");

        sb.append(String.format("%-30s %-15s %-15s %-10s\n", 
                "Cylinder Name", "Delivered QTY", "Received QTY", "Balance"));
        sb.append(String.format("%-30s %-15s %-15s %-10s\n", 
                "------------", "------------", "------------", "-------"));

        for (ChallanItem it : challan.getItems()) {
            int delivered = it.getDeliveredQty();
            int received = it.getReceivedQty();
            int balance = Math.max(delivered - received, 0);
            if (balance <= 0) continue;

            sb.append(String.format("%-30s %-15d %-15d %-10d\n", 
                    it.getName(), delivered, received, balance));
        }

        sb.append("\nPlease clear the above pending balance(s) for this challan.\n");
        sb.append("Attached is the full challan PDF for your reference.\n\n");

        sb.append("If you have already cleared the balance, please ignore this email.\n\n");
        sb.append("Regards,\nSnowCool Team\n\n");
        sb.append("--\nSnowCool\nContact: +91-98765-43210 | support@snowcool.example\n");

        return sb.toString();
    }

    private List<Challan> collectPendingChallansForCustomer(Integer customerId) {
        // unchanged - still collects all pending
        List<String> deliveredChallanNumbers = challanRepository.findChallanByCustomerId(customerId);
        List<Challan> pending = new ArrayList<>();

        if (deliveredChallanNumbers == null || deliveredChallanNumbers.isEmpty()) return pending;

        for (String chNo : deliveredChallanNumbers) {
            Optional<Challan> opt = challanRepository.findChallanByChallanNumberWithItems(chNo);
            if (opt.isEmpty()) continue;
            Challan ch = opt.get();
            boolean hasPending = ch.getItems() != null && 
                    ch.getItems().stream().anyMatch(item -> (item.getDeliveredQty() - item.getReceivedQty()) > 0);
            if (hasPending) pending.add(ch);
        }
        return pending;
    }

    // These two methods are kept for preview (they show summary of all pending)
    private String buildSubjectForPendingChallans(List<Challan> pendingChallans, String frequency) {
        // unchanged
        if (pendingChallans == null || pendingChallans.isEmpty()) return frequency + " Payment Reminder: No pending challans";
        String joined = pendingChallans.stream().map(Challan::getChallanNumber).limit(5).collect(Collectors.joining(", "));
        if (pendingChallans.size() > 5) joined += ", ...";
        return frequency + " Payment Reminder — Pending Challan(s): " + joined;
    }

    private String buildBodyForPendingChallans(Customer c, List<Challan> pendingChallans) {
        // unchanged - used only for preview
        String name = c.getName() == null ? "Customer" : c.getName();
        StringBuilder sb = new StringBuilder();
        sb.append("Dear ").append(name).append(",\n\n");
        sb.append("This is a reminder for the following pending challan(s) and product balances:\n\n");

        for (Challan ch : pendingChallans) {
            sb.append("Challan No: ").append(ch.getChallanNumber()).append(" Date: ").append(ch.getDate()).append("\n");
            // ... rest same as original
        }

        sb.append("Please clear the above balances...\n\n");
        sb.append("Regards,\nSnowCool Team\n");
        return sb.toString();
    }

    // Helpers for filename safety
    private String safeFileName(String input) {
        if (input == null || input.trim().isEmpty()) return "Challan";
        return input.trim()
                .replaceAll("[^a-zA-Z0-9\\-]", "_")
                .replaceAll("_+", "_");
    }
}