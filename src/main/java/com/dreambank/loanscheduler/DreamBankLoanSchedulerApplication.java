package com.dreambank.loanscheduler;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DreamBankLoanSchedulerApplication {
    public static void main(String[] args) {
        SpringApplication.run(DreamBankLoanSchedulerApplication.class, args);
    }
}