package com.dreambank.loanscheduler.service;

import com.dreambank.loanscheduler.config.NotificationProperties;
import com.dreambank.loanscheduler.model.Customer;
import com.dreambank.loanscheduler.model.LoanOffer;
import com.dreambank.loanscheduler.repository.LoanRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.services.sns.SnsClient;
import software.amazon.awssdk.services.sns.model.PublishRequest;

import java.util.UUID;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private final JavaMailSender mailSender;
    private final SnsClient snsClient;
    private final RestClient restClient;
    private final NotificationProperties properties;
    private final LoanRepository repository;

    public NotificationService(JavaMailSender mailSender, SnsClient snsClient, RestClient restClient,
                               NotificationProperties properties, LoanRepository repository) {
        this.mailSender = mailSender;
        this.snsClient = snsClient;
        this.restClient = restClient;
        this.properties = properties;
        this.repository = repository;
    }

    public void sendNewOffer(Customer customer, LoanOffer offer) {
        String subject = "🏦 Dream Bank | Your Pre-Approved Loan Offer is Ready - "
                + (StringUtils.hasText(customer.bankName()) ? customer.bankName() : "Dream Bank");
        boolean emailSent = false;
        if (properties.emailEnabled() && StringUtils.hasText(customer.email())) {
            try {
                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                helper.setFrom(properties.mailFrom());
                helper.setTo(customer.email());
                helper.setSubject(subject);
                helper.setText(emailHtml(customer, offer), true);
                mailSender.send(message);
                emailSent = true;
            } catch (Exception ex) {
                log.error("Email notification failed for offer {}: {}", offer.offerId(), ex.getMessage());
            }
        }

        sendSms(customer, offer, false, null);
        sendWhatsApp(customer, offer, false, null);
        if (StringUtils.hasText(customer.email())) {
            try {
                repository.insertEmailHistory(UUID.randomUUID().toString(), customer.accountNumber(),
                        customer.email(), subject, emailSent ? "SENT" : (properties.emailEnabled() ? "FAILED" : "SKIPPED"));
            } catch (Exception ex) {
                log.error("Could not write EMAIL_HISTORY for offer {}: {}", offer.offerId(), ex.getMessage());
            }
        }
    }

    public void notifyExistingOffer(Customer customer, String loanType) {
        sendSms(customer, null, true, loanType);
        sendWhatsApp(customer, null, true, loanType);
    }

    private void sendSms(Customer customer, LoanOffer offer, boolean existing, String existingLoanType) {
        if (!properties.snsEnabled()) return;
        try {
            String phone = customer.mobileNumber();
            if (!StringUtils.hasText(phone)) return;
            String normalized = phone.startsWith("+") ? phone : "+91" + phone.replaceAll("\\D", "");
            String body = existing
                    ? "Dream Bank: You already have an active " + existingLoanType + " offer. Account ending " + lastFour(customer.accountNumber()) + "."
                    : "Dream Bank: Your pre-approved " + offer.loanType() + " offer is ready. Amount INR " + offer.offerAmount()
                    + ", interest " + offer.interestRate() + "%, tenure " + offer.tenure() + " months. Account ending " + lastFour(customer.accountNumber()) + ".";
            snsClient.publish(PublishRequest.builder().phoneNumber(normalized).message(body).build());
        } catch (Exception ex) {
            log.error("SNS notification failed for customer {}: {}", customer.customerId(), ex.getMessage());
        }
    }

    private void sendWhatsApp(Customer customer, LoanOffer offer, boolean existing, String existingLoanType) {
        if (!properties.whatsappEnabled()) return;
        try {
            String url = properties.ultramsgBaseUrl() + "/" + properties.ultramsgInstanceId() + "/messages/chat";
            String text = existing
                    ? "Dream Bank: You already have an active " + existingLoanType + " offer. Account ending " + lastFour(customer.accountNumber()) + "."
                    : "Dream Bank: Your pre-approved " + offer.loanType() + " offer is ready. Amount INR " + offer.offerAmount()
                    + ", interest " + offer.interestRate() + "%, tenure " + offer.tenure() + " months.";
            restClient.post().uri(url).body(java.util.Map.of("token", properties.ultramsgToken(),
                    "to", "91" + customer.mobileNumber().replaceAll("\\D", ""), "body", text)).retrieve().toBodilessEntity();
        } catch (Exception ex) {
            log.error("WhatsApp notification failed for customer {}: {}", customer.customerId(), ex.getMessage());
        }
    }

    private String emailHtml(Customer c, LoanOffer o) {
        return """
                <!doctype html><html><body style="font-family:Arial;background:#eef3f8;padding:24px">
                <div style="max-width:680px;margin:auto;background:white;padding:28px;border-radius:12px">
                <h1 style="color:#003366">🏦 Dream Bank</h1><h2>Exclusive Pre-Approved Loan Offer</h2>
                <p>Dear %s, congratulations! Your pre-approved offer is ready.</p>
                <table cellpadding="10"><tr><td>Loan type</td><td>%s</td></tr>
                <tr><td>Eligible amount</td><td>₹ %s</td></tr><tr><td>Interest rate</td><td>%s%% p.a.</td></tr>
                <tr><td>Tenure</td><td>%d months</td></tr><tr><td>Account</td><td>XXXXXX%s</td></tr></table>
                <p>Offer validity: one month. Terms and conditions apply.</p><p>Dream Bank</p></div></body></html>
                """.formatted(escape(c.fullName()), o.loanType(), o.offerAmount(), o.interestRate(),
                o.tenure(), lastFour(c.accountNumber()));
    }

    private String lastFour(String account) {
        if (!StringUtils.hasText(account)) return "0000";
        String digits = account.replaceAll("\\s", "");
        return digits.substring(Math.max(0, digits.length() - 4));
    }

    private String escape(String value) {
        if (value == null) return "Customer";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}