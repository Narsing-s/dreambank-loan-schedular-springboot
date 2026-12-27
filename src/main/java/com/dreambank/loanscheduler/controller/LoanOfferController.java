package com.dreambank.loanscheduler.controller;

import com.dreambank.loanscheduler.model.LoanOffer;
import com.dreambank.loanscheduler.model.LoanRecommendation;
import com.dreambank.loanscheduler.model.ProcessingSummary;
import com.dreambank.loanscheduler.repository.LoanRepository;
import com.dreambank.loanscheduler.service.EligibilityService;
import com.dreambank.loanscheduler.service.LoanProcessingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class LoanOfferController {
    private final LoanRepository repository;
    private final LoanProcessingService processingService;
    private final EligibilityService eligibilityService;

    public LoanOfferController(LoanRepository repository, LoanProcessingService processingService,
                               EligibilityService eligibilityService) {
        this.repository = repository;
        this.processingService = processingService;
        this.eligibilityService = eligibilityService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP", "application", "dreambank-loan-scheduler");
    }

    /**
     * Preview only: this exposes the current demonstration balance-band mapping.
     * It does not create an offer or constitute an underwriting decision.
     */
    @GetMapping("/loan-recommendations/preview")
    public LoanRecommendation previewRecommendation(@RequestParam String accountNumber) {
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "accountNumber is required");
        }
        var customer = repository.findCustomerByAccountNumber(accountNumber.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer not found"));
        return eligibilityService.recommend(customer);
    }

    @GetMapping("/loan-offers")
    public List<LoanOffer> getOffers(@RequestParam(required = false) String accountNumber,
                                     @RequestParam(required = false) String status) {
        return repository.findOffers(accountNumber, status);
    }

    @PostMapping("/loan-offers/process")
    public ResponseEntity<ProcessingSummary> processOffers() {
        return ResponseEntity.ok(processingService.processActiveCustomers());
    }
}
