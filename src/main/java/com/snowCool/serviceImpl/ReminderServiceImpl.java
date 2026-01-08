package com.snowCool.serviceImpl;

import com.snowCool.dto.EmailPreview;
import com.snowCool.dto.EmailRequest;
import com.snowCool.model.Challan;
import com.snowCool.model.ChallanItem;
import com.snowCool.model.Customer;
import com.snowCool.repositories.ChallanRepository;
import com.snowCool.repositories.CustomerRepository;
import com.snowCool.service.EmailService;
import com.snowCool.service.ReminderService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class ReminderServiceImpl implements ReminderService {

    private final CustomerRepository customerRepository;
    private final ChallanRepository challanRepository;
    private final EmailService emailService;

    public ReminderServiceImpl(CustomerRepository customerRepository, ChallanRepository challanRepository, EmailService emailService) {
        this.customerRepository = customerRepository;
        this.challanRepository = challanRepository;
        this.emailService = emailService;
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
        Customer c = customerRepository.findById(customerId).orElse(null);
        if (c == null) throw new IllegalArgumentException("Customer not found: " + customerId);
        String normalized = frequency == null ? "Daily" : frequency.trim();

        // Build preview using same logic as sendForReminder but without sending
        List<Challan> pendingChallans = collectPendingChallansForCustomer(customerId);
        String subject = buildSubjectForPendingChallans(pendingChallans, normalized);
        String body = buildBodyForPendingChallans(c, pendingChallans);
        return new EmailPreview(subject, body);
    }

    @Override
    public void sendChallanCreatedNotification(Challan challan) throws Exception {
        if (challan == null) return;
        Customer c = challan.getCustomer();
        if (c == null || c.getEmail() == null || c.getEmail().isBlank()) return; // nothing to do

        String challanNo = challan.getChallanNumber() == null ? "(unknown)" : challan.getChallanNumber();
        String challanDate = challan.getDate() == null ? "(date not provided)" : challan.getDate();

        String subject = "New Challan Created: " + challanNo;

        StringBuilder body = new StringBuilder();
        String name = c.getName() == null ? "Customer" : c.getName();
        body.append("Dear ").append(name).append(",\n\n");
        body.append("A new challan has been created for your account:\n\n");
        body.append("Challan Number: ").append(challanNo).append("\n");
        body.append("Date: ").append(challanDate).append("\n\n");
        body.append("Please review this challan and arrange payment if applicable. If you have any questions, reply to this email or contact our support team.\n\n");
        body.append("Regards,\n");
        body.append("SnowCool Team\n\n");
        body.append("--\n");
        body.append("SnowCool\n");
        body.append("Contact: +91-98765-43210 | support@snowcool.example\n");

        EmailRequest r = new EmailRequest();
        r.setTo(List.of(c.getEmail()));
        r.setSubject(subject);
        r.setBody(body.toString());

        emailService.sendSimpleEmail(r);
    }

    // Example scheduled tasks: runs at 9:00 AM server time
    @Scheduled(cron = "0 0 9 * * ?") // every day at 09:00
    public void scheduledDaily() {
        try { sendForReminder("Daily"); } catch (Exception ex) { ex.printStackTrace(); }
    }

    @Scheduled(cron = "0 0 10 ? * MON") // every Monday at 10:00
    public void scheduledWeekly() {
        try { sendForReminder("Weekly"); } catch (Exception ex) { ex.printStackTrace(); }
    }

    @Scheduled(cron = "0 0 11 1 * ?") // 1st day of month at 11:00
    public void scheduledMonthly() {
        try { sendForReminder("Monthly"); } catch (Exception ex) { ex.printStackTrace(); }
    }

    private void sendForReminder(String reminderValue) throws Exception {
        List<Customer> customers = customerRepository.findByReminderIgnoreCase(reminderValue);
        if (customers == null || customers.isEmpty()) return;

        for (Customer c : customers) {
            if (c.getEmail() == null || c.getEmail().isBlank()) continue;

            List<Challan> pendingChallans = collectPendingChallansForCustomer(c.getId());
            if (pendingChallans.isEmpty()) continue; // nothing to remind

            String subject = buildSubjectForPendingChallans(pendingChallans, reminderValue);
            String body = buildBodyForPendingChallans(c, pendingChallans);

            try {
                EmailRequest r = new EmailRequest();
                r.setTo(List.of(c.getEmail()));
                r.setSubject(subject);
                r.setBody(body);
                emailService.sendSimpleEmail(r);
            } catch (Exception ex) {
                System.err.println("Failed to send reminder to " + c.getEmail());
                ex.printStackTrace();
            }
        }
    }

    // Collect only challans for which at least one item has Delivered - Received > 0
    private List<Challan> collectPendingChallansForCustomer(Integer customerId) {
        List<String> deliveredChallanNumbers = challanRepository.findChallanByCustomerId(customerId);
        List<Challan> pending = new ArrayList<>();
        if (deliveredChallanNumbers == null || deliveredChallanNumbers.isEmpty()) return pending;

        for (String chNo : deliveredChallanNumbers) {
            Optional<Challan> opt = challanRepository.findChallanByChallanNumberWithItems(chNo);
            if (opt.isEmpty()) continue;
            Challan ch = opt.get();
            boolean hasPending = ch.getItems() != null && ch.getItems().stream()
                    .anyMatch(item -> (item.getDeliveredQty() - item.getReceivedQty()) > 0);
            if (hasPending) pending.add(ch);
        }
        return pending;
    }

    private String buildSubjectForPendingChallans(List<Challan> pendingChallans, String frequency) {
        if (pendingChallans == null || pendingChallans.isEmpty()) return frequency + " Payment Reminder: No pending challans";
        String joined = pendingChallans.stream().map(Challan::getChallanNumber).limit(5).collect(Collectors.joining(", "));
        if (pendingChallans.size() > 5) joined += ", ...";
        return frequency + " Payment Reminder — Pending Challan(s): " + joined;
    }

    private String buildBodyForPendingChallans(Customer c, List<Challan> pendingChallans) {
        String name = c.getName() == null ? "Customer" : c.getName();
        StringBuilder sb = new StringBuilder();
        sb.append("Dear ").append(name).append(",\n\n");
        sb.append("This is a reminder for the following pending challan(s) and product balances:\\n\n");

        for (Challan ch : pendingChallans) {
            sb.append("Challan No: ").append(ch.getChallanNumber()).append("    Date: ").append(ch.getDate()).append("\n");
            sb.append(String.format("%-30s %-15s %-15s %-10s\n", "Cylinder Name", "Delivered QTY", "Received QTY", "Balance"));
            sb.append(String.format("%-30s %-15s %-15s %-10s\n", "------------", "------------", "------------", "-------"));
            for (ChallanItem it : ch.getItems()) {
                int delivered = it.getDeliveredQty();
                int received = it.getReceivedQty();
                int balance = Math.max(delivered - received, 0);
                if (balance <= 0) continue; // only show items that still have balance
                sb.append(String.format("%-30s %-15d %-15d %-10d\n", it.getName(), delivered, received, balance));
            }
            sb.append("\n");
        }

        sb.append("Please clear the above balances for all products listed against each challan. Once the balance for every product in a challan is zero, reminders for that challan will stop.\n\n");
        sb.append("If you have any questions, reply to this email or contact our support team.\n\n");
        sb.append("Regards,\n");
        sb.append("SnowCool Team\n\n");
        sb.append("--\n");
        sb.append("SnowCool\n");
        sb.append("Contact: +91-98765-43210 | support@snowcool.example\n");
        sb.append("Unsubscribe: https://portal.snowcool.example/unsubscribe/").append(c.getId()).append("\n");

        return sb.toString();
    }
}
