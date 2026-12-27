package com.dreambank.loanscheduler.service;

import com.dreambank.loanscheduler.model.Customer;
import com.dreambank.loanscheduler.model.LoanOffer;
import com.dreambank.loanscheduler.model.LoanRecommendation;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class EligibilityService {
    private static final BigDecimal HOME_THRESHOLD = new BigDecimal("500000");
    private static final BigDecimal CAR_THRESHOLD = new BigDecimal("200000");
    private static final String DEMO_NOTICE =
            "Demonstration recommendation only. Balance bands are not a credit score, affordability assessment, " +
            "pre-approval, or a lending decision. Real lending requires verified income, liabilities, " +
            "repayment history, consent, policy checks and human/compliant underwriting.";

    /**
     * Returns the existing balance-band mapping with a human-readable explanation.
     * The thresholds and indicative terms intentionally match the original implementation.
     */
    public LoanRecommendation recommend(Customer customer) {
        BigDecimal balance = customer.balance() == null ? BigDecimal.ZERO : customer.balance();

        if (balance.compareTo(HOME_THRESHOLD) >= 0) {
            return new LoanRecommendation("BALANCE_BAND_HOME_500K", "HOME LOAN",
                    new BigDecimal("5000000"), new BigDecimal("8.25"), 240,
                    "Balance is at least INR 500,000; the existing demo rule maps this band to a home-loan offer.",
                    DEMO_NOTICE);
        }
        if (balance.compareTo(CAR_THRESHOLD) >= 0) {
            return new LoanRecommendation("BALANCE_BAND_CAR_200K", "CAR LOAN",
                    new BigDecimal("1000000"), new BigDecimal("9.25"), 84,
                    "Balance is at least INR 200,000 and below INR 500,000; the existing demo rule maps this band to a car-loan offer.",
                    DEMO_NOTICE);
        }
        return new LoanRecommendation("BALANCE_BAND_PERSONAL_BELOW_200K", "PERSONAL LOAN",
                new BigDecimal("200000"), new BigDecimal("11.50"), 60,
                "Balance is below INR 200,000; the existing demo rule maps this band to a personal-loan offer.",
                DEMO_NOTICE);
    }

    public LoanOffer createOffer(Customer customer) {
        LoanRecommendation recommendation = recommend(customer);
        LocalDateTime now = LocalDateTime.now();
        String offerId = "OFF-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new LoanOffer(offerId, customer.accountNumber(), customer.customerId(), customer.fullName(),
                customer.email(), customer.mobileNumber(), customer.balance() == null ? BigDecimal.ZERO : customer.balance(),
                recommendation.loanType(), recommendation.indicativeAmount(),
                recommendation.indicativeAnnualInterestRate(), recommendation.indicativeTenureMonths(),
                "ACTIVE", now, now.plusMonths(1));
    }
}
