package com.dreambank.loanscheduler.controller;

import com.dreambank.loanscheduler.model.LoanApplication;
import com.dreambank.loanscheduler.model.LoanApplicationRequest;
import com.dreambank.loanscheduler.model.LoanDecisionRequest;
import com.dreambank.loanscheduler.service.LoanApplicationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/loan-applications")
public class LoanApplicationController {
    private final LoanApplicationService service;

    public LoanApplicationController(LoanApplicationService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<LoanApplication> submit(@Valid @RequestBody LoanApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.submit(request));
    }

    @GetMapping
    public List<LoanApplication> list(@RequestParam(required = false) String accountNumber) {
        return service.list(accountNumber);
    }

    @PostMapping("/{applicationId}/decision")
    public LoanApplication decide(@PathVariable String applicationId,
                                  @Valid @RequestBody LoanDecisionRequest request,
                                  Principal principal) {
        return service.decide(applicationId, request.decision(), principal.getName(), request.note());
    }

    @PostMapping("/{applicationId}/accept")
    public LoanApplication accept(@PathVariable String applicationId) {
        return service.accept(applicationId);
    }
}
