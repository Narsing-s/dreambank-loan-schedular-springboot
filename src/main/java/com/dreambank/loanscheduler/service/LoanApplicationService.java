package com.dreambank.loanscheduler.service;

import com.dreambank.loanscheduler.model.LoanApplication;
import com.dreambank.loanscheduler.model.LoanApplicationRequest;
import com.dreambank.loanscheduler.repository.LoanApplicationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class LoanApplicationService {
    private final LoanApplicationRepository repository;

    public LoanApplicationService(LoanApplicationRepository repository) {
        this.repository = repository;
    }

    public LoanApplication submit(LoanApplicationRequest request) {
        var offer = repository.findActiveOffer(request.offerId().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Active loan offer not found"));
        if (request.requestedAmount().compareTo(offer.offerAmount()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Requested amount cannot exceed the active offer amount");
        }
        if (repository.hasOpenApplication(offer.offerId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "An application is already open for this offer");
        }
        String id = "APP-" + UUID.randomUUID().toString().toUpperCase(Locale.ROOT);
        repository.insert(new LoanApplication(id, offer.offerId(), offer.accountNumber(), offer.customerId(),
                offer.loanType(), request.requestedAmount(), "SUBMITTED", null, null, null,
                null, null, null, null));
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Application was saved but could not be read"));
    }

    public List<LoanApplication> list(String accountNumber) {
        return repository.findAll(accountNumber);
    }

    public LoanApplication decide(String applicationId, String decision, String reviewer, String note) {
        String normalized = decision == null ? "" : decision.trim().toUpperCase(Locale.ROOT);
        if (!normalized.equals("APPROVED") && !normalized.equals("REJECTED")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "decision must be APPROVED or REJECTED");
        }
        if (normalized.equals("REJECTED") && (note == null || note.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A reason is required when rejecting an application");
        }
        if (repository.decide(applicationId, normalized, reviewer, note) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Application not found or no longer in SUBMITTED status");
        }
        return repository.findById(applicationId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
    }

    public LoanApplication accept(String applicationId) {
        if (repository.accept(applicationId) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only an APPROVED application can be accepted");
        }
        return repository.findById(applicationId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found"));
    }
}
