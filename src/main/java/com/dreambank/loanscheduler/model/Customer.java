package com.dreambank.loanscheduler.model;

import java.math.BigDecimal;

public record Customer(
        Long customerId,
        String fullName,
        String accountNumber,
        String email,
        String mobileNumber,
        String bankName,
        BigDecimal balance) {
}