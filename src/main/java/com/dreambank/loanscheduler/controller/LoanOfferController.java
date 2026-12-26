package com.dreambank.loanscheduler.controller;

import com.dreambank.loanscheduler.model.LoanOffer;
import com.dreambank.loanscheduler.model.ProcessingSummary;
import com.dreambank.loanscheduler.repository.LoanRepository;
import com.dreambank.loanscheduler.service.LoanProcessingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;\nimport java.util.Map;

@RestController
@RequestMapping("/api")
public class LoanOfferController {
    private final LoanRepository repository;
    private final LoanProcessingService processingService;

    public LoanOfferController(LoanRepository repository, LoanProcessingService processingService) {
        this.repository = repository;
        this.processingService = processingService;
    }

    @GetMapping("/health")\n    public Map<String, String> health() {\n        return Map.of("status", "UP", "application", "dreambank-loan-scheduler");\n    }\n\n    @GetMapping("/loan-offers")
    public List<LoanOffer> getOffers(@RequestParam(required = false) String accountNumber,
                                     @RequestParam(required = false) String status) {
        return repository.findOffers(accountNumber, status);
    }

    @PostMapping("/loan-offers/process")
    public ResponseEntity<ProcessingSummary> processOffers() {
        return ResponseEntity.ok(processingService.processActiveCustomers());
    }
}