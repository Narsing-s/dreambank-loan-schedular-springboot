package com.dreambank.loanscheduler.service;

import com.dreambank.loanscheduler.model.Customer;
import com.dreambank.loanscheduler.model.LoanOffer;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
public class EligibilityService {
    public LoanOffer createOffer(Customer customer) {
        BigDecimal balance = customer.balance() == null ? BigDecimal.ZERO : customer.balance();
        String type;
        BigDecimal amount;
        BigDecimal rate;
        int tenure;

        if (balance.compareTo(new BigDecimal("500000")) >= 0) {
            type = "HOME LOAN"; amount = new BigDecimal("5000000"); rate = new BigDecimal("8.25"); tenure = 240;
        } else if (balance.compareTo(new BigDecimal("200000")) >= 0) {
            type = "CAR LOAN"; amount = new BigDecimal("1000000"); rate = new BigDecimal("9.25"); tenure = 84;
        } else {
            type = "PERSONAL LOAN"; amount = new BigDecimal("200000"); rate = new BigDecimal("11.50"); tenure = 60;
        }

        LocalDateTime now = LocalDateTime.now();
        String offerId = "OFF-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return new LoanOffer(offerId, customer.accountNumber(), customer.customerId(), customer.fullName(),
                customer.email(), customer.mobileNumber(), balance, type, amount, rate, tenure,
                "ACTIVE", now, now.plusMonths(1));
    }
}