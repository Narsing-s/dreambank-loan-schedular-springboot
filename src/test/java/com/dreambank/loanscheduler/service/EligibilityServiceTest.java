package com.dreambank.loanscheduler.service;

import com.dreambank.loanscheduler.model.Customer;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class EligibilityServiceTest {
    private final EligibilityService service = new EligibilityService();

    @Test
    void createsHomeLoanAtFiveLakhBoundary() {
        var offer = service.createOffer(customer("500000"));
        assertThat(offer.loanType()).isEqualTo("HOME LOAN");
        assertThat(offer.offerAmount()).isEqualByComparingTo("5000000");
        assertThat(offer.interestRate()).isEqualByComparingTo("8.25");
        assertThat(offer.tenure()).isEqualTo(240);
    }

    @Test
    void createsCarLoanAtTwoLakhBoundary() {
        var offer = service.createOffer(customer("200000"));
        assertThat(offer.loanType()).isEqualTo("CAR LOAN");
        assertThat(offer.offerAmount()).isEqualByComparingTo("1000000");
    }

    @Test
    void createsPersonalLoanBelowTwoLakh() {
        var offer = service.createOffer(customer("199999.99"));
        assertThat(offer.loanType()).isEqualTo("PERSONAL LOAN");
        assertThat(offer.interestRate()).isEqualByComparingTo("11.50");
        assertThat(offer.tenure()).isEqualTo(60);
    }

    private Customer customer(String balance) {
        return new Customer(1L, "Test Customer", "1234567890", "test@example.com",
                "9999999999", "Dream Bank", new BigDecimal(balance));
    }
}