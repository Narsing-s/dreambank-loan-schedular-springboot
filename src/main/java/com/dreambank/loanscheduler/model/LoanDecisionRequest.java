package com.dreambank.loanscheduler.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoanDecisionRequest(
        @NotBlank String decision,
        @Size(max = 1000) String note) {
}
