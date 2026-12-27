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

    @Test
    void recommendsHomeLoanImmediatelyAboveFiveLakhBoundary() {
        var recommendation = service.recommend(customer("500000.01"));
        assertThat(recommendation.ruleCode()).isEqualTo("BALANCE_BAND_HOME_500K");
        assertThat(recommendation.loanType()).isEqualTo("HOME LOAN");
    }

    @Test
    void recommendsCarLoanImmediatelyBelowFiveLakhBoundary() {
        var recommendation = service.recommend(customer("499999.99"));
        assertThat(recommendation.ruleCode()).isEqualTo("BALANCE_BAND_CAR_200K");
        assertThat(recommendation.loanType()).isEqualTo("CAR LOAN");
    }

    @Test
    void recommendsPersonalLoanAtZeroBalanceWithoutCallingItAnApproval() {
        var recommendation = service.recommend(customer("0"));
        assertThat(recommendation.loanType()).isEqualTo("PERSONAL LOAN");
        assertThat(recommendation.importantNotice()).contains("not a credit score", "not an underwriting");
        assertThat(recommendation.ruleExplanation()).contains("below INR 200,000");
    }

    @Test
    void treatsNullBalanceAsZeroForRecommendation() {
        var recommendation = service.recommend(new Customer(1L, "Test Customer", "1234567890",
                "test@example.com", "9999999999", "Dream Bank", null));
        assertThat(recommendation.loanType()).isEqualTo("PERSONAL LOAN");
    }

    @Test
    void createsUniqueOfferIdentifiersAndOneMonthExpiry() {
        var first = service.createOffer(customer("500000"));
        var second = service.createOffer(customer("500000"));
        assertThat(first.offerId()).startsWith("OFF-");
        assertThat(first.offerId()).isNotEqualTo(second.offerId());
        assertThat(first.expireDate()).isEqualTo(first.createdAt().plusMonths(1));
    }

    private Customer customer(String balance) {
        return new Customer(1L, "Test Customer", "1234567890", "test@example.com",
                "9999999999", "Dream Bank", new BigDecimal(balance));
    }
}
