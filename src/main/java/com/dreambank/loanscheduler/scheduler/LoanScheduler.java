package com.dreambank.loanscheduler.scheduler;

import com.dreambank.loanscheduler.service.LoanProcessingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LoanScheduler {
    private static final Logger log = LoggerFactory.getLogger(LoanScheduler.class);
    private final LoanProcessingService processingService;
    private final boolean enabled;

    public LoanScheduler(LoanProcessingService processingService,
                         @Value("${app.scheduler.enabled:false}") boolean enabled) {
        this.processingService = processingService;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${app.scheduler.fixed-delay-ms:3600000}")
    public void runScheduledJob() {
        if (!enabled) {
            log.debug("Scheduled loan processing is disabled; set SCHEDULER_ENABLED=true to enable.");
            return;
        }
        processingService.processActiveCustomers();
    }
}