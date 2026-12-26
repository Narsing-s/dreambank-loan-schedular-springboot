package com.dreambank.loanscheduler.service;

import com.dreambank.loanscheduler.model.Customer;
import com.dreambank.loanscheduler.model.LoanOffer;
import com.dreambank.loanscheduler.model.ProcessingSummary;
import com.dreambank.loanscheduler.repository.LoanRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class LoanProcessingService {
    private static final Logger log = LoggerFactory.getLogger(LoanProcessingService.class);
    private final LoanRepository repository;
    private final EligibilityService eligibility;
    private final NotificationService notifications;

    public LoanProcessingService(LoanRepository repository, EligibilityService eligibility,
                                 NotificationService notifications) {
        this.repository = repository;
        this.eligibility = eligibility;
        this.notifications = notifications;
    }

    public ProcessingSummary processActiveCustomers() {
        List<Customer> customers = repository.findActiveCustomers();
        int created = 0, skipped = 0, failed = 0;
        log.info("Loan scheduler started. Active customers found: {}", customers.size());
        for (Customer customer : customers) {
            try {
                LoanOffer candidate = eligibility.createOffer(customer);
                var existing = repository.findActiveOffer(customer.accountNumber(), candidate.loanType());
                if (existing.isPresent()) {
                    skipped++;
                    log.info("Active {} offer already exists for customer {}; skipping creation",
                            candidate.loanType(), customer.customerId());
                    notifications.notifyExistingOffer(customer, candidate.loanType());
                    continue;
                }
                repository.insertOffer(candidate);
                created++;
                log.info("Created offer {} for customer {}", candidate.offerId(), customer.customerId());
                notifications.sendNewOffer(customer, candidate);
            } catch (Exception ex) {
                failed++;
                log.error("Customer processing failed for customer {}: {}", customer.customerId(), ex.getMessage(), ex);
            }
        }
        ProcessingSummary summary = new ProcessingSummary(customers.size(), created, skipped, failed);
        log.info("Loan scheduler completed: {}", summary);
        return summary;
    }
}