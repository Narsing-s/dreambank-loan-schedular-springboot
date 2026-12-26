package com.dreambank.loanscheduler.model;

public record ProcessingSummary(int customersRead, int offersCreated, int existingOffersSkipped, int failed) {
}