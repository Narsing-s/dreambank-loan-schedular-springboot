package com.dreambank.loanscheduler.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LoanApplication(
        String applicationId,
        String offerId,
        String accountNumber,
        Long customerId,
        String loanType,
        BigDecimal requestedAmount,
        String status,
        LocalDateTime submittedAt,
        LocalDateTime decidedAt,
        String decidedBy,
        String decisionNote,
        LocalDateTime acceptedAt,
        LocalDateTime disbursedAt,
        String disbursementReference) {
}
