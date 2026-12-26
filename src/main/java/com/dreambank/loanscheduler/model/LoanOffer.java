package com.dreambank.loanscheduler.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LoanOffer(
        String offerId,
        String accountNumber,
        Long customerId,
        String customerName,
        String email,
        String mobile,
        BigDecimal balance,
        String loanType,
        BigDecimal offerAmount,
        BigDecimal interestRate,
        int tenure,
        String status,
        LocalDateTime createdAt,
        LocalDateTime expireDate) {
}