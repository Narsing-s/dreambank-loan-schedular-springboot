package com.dreambank.loanscheduler.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.notifications")
public record NotificationProperties(
        boolean emailEnabled,
        String mailFrom,
        boolean snsEnabled,
        boolean whatsappEnabled,
        String awsRegion,
        String ultramsgBaseUrl,
        String ultramsgInstanceId,
        String ultramsgToken) {
}