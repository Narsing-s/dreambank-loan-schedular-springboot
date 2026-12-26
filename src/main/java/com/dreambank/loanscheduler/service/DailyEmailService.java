package com.dreambank.loanscheduler.service;

import com.dreambank.loanscheduler.config.NotificationProperties;
import com.dreambank.loanscheduler.model.DailyEmailRecipient;
import com.dreambank.loanscheduler.model.LoanOffer;
import com.dreambank.loanscheduler.repository.LoanRepository;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class DailyEmailService {
    private static final Logger log = LoggerFactory.getLogger(DailyEmailService.class);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private final JavaMailSender mailSender;
    private final LoanRepository repository;
    private final NotificationProperties properties;
    private final boolean dailyEmailEnabled;

    public DailyEmailService(JavaMailSender mailSender, LoanRepository repository,
                             NotificationProperties properties,
                             @Value("\x24{app.notifications.daily-email-enabled:false}") boolean dailyEmailEnabled) {
        this.mailSender = mailSender;
        this.repository = repository;
        this.properties = properties;
        this.dailyEmailEnabled = dailyEmailEnabled;
    }

    public DailyEmailSummary sendActiveOfferDigest(String slot) {
        String normalizedSlot = slot == null ? "" : slot.trim().toLowerCase();
        if (!normalizedSlot.equals("morning") && !normalizedSlot.equals("evening")) {
            throw new IllegalArgumentException("slot must be morning or evening");
        }
        if (!dailyEmailEnabled || !properties.emailEnabled()) {
            return new DailyEmailSummary(0, 0, 0, 0, "disabled");
        }
        if (!StringUtils.hasText(properties.mailFrom())) {
            throw new IllegalStateException("MAIL_FROM must be configured before daily emails can be sent");
        }

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        int found = 0, sent = 0, skipped = 0, failed = 0;
        for (DailyEmailRecipient recipient : repository.findActiveEmailRecipients()) {
            found++;
            var customer = recipient.customer();
            var offer = recipient.offer();
            String subject = "DreamBank | Active loan offer update | " + today + " | "
                    + normalizedSlot + " | " + offer.offerId();
            boolean smtpAccepted = false;
            boolean historyClaimed = false;
            try {
                if (repository.hasEmailAttempt(customer.accountNumber(), customer.email(), subject)) {
                    skipped++;
                    continue;
                }
                // Claim the slot before sending. PROCESSING is treated as already attempted,
                // preventing duplicate messages if the process stops after SMTP accepts the email.
                repository.insertEmailHistory(UUID.randomUUID().toString(), customer.accountNumber(),
                        customer.email(), subject, "PROCESSING");
                historyClaimed = true;

                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                helper.setFrom(properties.mailFrom());
                helper.setTo(customer.email());
                helper.setSubject(subject);
                helper.setText(textBody(customer.fullName(), offer), htmlBody(customer.fullName(), offer));
                mailSender.send(message);
                smtpAccepted = true;
                repository.updateEmailHistoryStatus(customer.accountNumber(), customer.email(), subject, "SENT");
                sent++;
            } catch (Exception ex) {
                failed++;
                log.error("Daily email failed for offer {} and customer {}: {}", offer.offerId(),
                        customer.customerId(), ex.getMessage());
                if (historyClaimed && !smtpAccepted) {
                    try {
                        repository.updateEmailHistoryStatus(customer.accountNumber(), customer.email(), subject, "FAILED");
                    } catch (Exception historyError) {
                        log.error("Could not update daily email failure for offer {}: {}", offer.offerId(),
                                historyError.getMessage());
                    }
                } else if (!historyClaimed) {
                    log.error("Could not claim email-history slot for offer {}; no email was sent", offer.offerId());
                } else {
                    // SMTP accepted the message but the SENT history update failed. Leave PROCESSING
                    // so the next run will not send a duplicate.
                    log.error("Email accepted by SMTP but history update failed for offer {}; manual review required",
                            offer.offerId());
                }
            }
        }
        log.info("Daily {} email run completed for {}: found={}, sent={}, skipped={}, failed={}",
                normalizedSlot, today, found, sent, skipped, failed);
        return new DailyEmailSummary(found, sent, skipped, failed, "enabled");
    }

    private String htmlBody(String name, LoanOffer offer) {
        return """
                <!doctype html><html><body style="font-family:Arial,sans-serif;background:#eef3f8;padding:24px;color:#172033">
                <div style="max-width:620px;margin:auto;background:#fff;padding:28px;border-radius:14px">
                <h1 style="color:#123d70">DreamBank</h1><h2>Your loan offer update</h2>
                <p>Dear %s,</p><p>This is a reminder that the following indicative loan offer is currently available for your review.</p>
                <table cellpadding="9" cellspacing="0"><tr><td>Offer reference</td><td>%s</td></tr>
                <tr><td>Loan type</td><td>%s</td></tr><tr><td>Indicative amount</td><td>₹%s</td></tr>
                <tr><td>Indicative interest</td><td>%s%% p.a.</td></tr><tr><td>Tenure</td><td>%d months</td></tr>
                <tr><td>Account ending</td><td>•••• %s</td></tr></table>
                <p>This is not a final loan approval. The offer is subject to verification and applicable bank terms.
                Please use the bank's official channels to verify details. Never share passwords, PINs or OTPs by email.</p>
                <p>Regards,<br>DreamBank</p><small>This is an automated notification.</small></div></body></html>
                """.formatted(escape(name), escape(offer.offerId()), escape(offer.loanType()), offer.offerAmount(),
                offer.interestRate(), offer.tenure(), lastFour(offer.accountNumber()));
    }

    private String textBody(String name, LoanOffer offer) {
        return "DreamBank — Your loan offer update\n\nDear " + (StringUtils.hasText(name) ? name : "Customer")
                + ",\nAn indicative offer is currently available for review.\nOffer reference: " + offer.offerId()
                + "\nLoan type: " + offer.loanType() + "\nIndicative amount: INR " + offer.offerAmount()
                + "\nIndicative interest: " + offer.interestRate() + "% p.a.\nTenure: " + offer.tenure()
                + " months\nAccount ending: " + lastFour(offer.accountNumber())
                + "\n\nThis is not a final approval. Verify through official bank channels. Never share passwords, PINs or OTPs.";
    }

    private String lastFour(String account) {
        if (!StringUtils.hasText(account)) return "0000";
        String digits = account.replaceAll("\\s", "");
        return digits.substring(Math.max(0, digits.length() - 4));
    }

    private String escape(String value) {
        if (value == null) return "Customer";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\\"", "&quot;").replace("'", "&#39;");
    }

    public record DailyEmailSummary(int activeOffersFound, int emailsSent, int emailsSkipped,
                                    int emailsFailed, String emailMode) { }
}
