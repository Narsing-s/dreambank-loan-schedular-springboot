package com.dreambank.loanscheduler.model;

import java.math.BigDecimal;

/**
 * Transparent preview of the repository's current balance-band mapping.
 * This is a demonstration rule, not a credit decision or underwriting approval.
 */
public record LoanRecommendation(
        String ruleCode,
        String loanType,
        BigDecimal indicativeAmount,
        BigDecimal indicativeAnnualInterestRate,
        int indicativeTenureMonths,
        String ruleExplanation,
        String importantNotice) {
}
