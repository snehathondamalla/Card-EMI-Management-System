package com.example.emi.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Runs daily (cron configurable). If the app runs on several servers, every server would run this:
 * production fix is a distributed lock such as ShedLock so only one instance executes it.
 */
@Component
public class OverdueJob {

    private static final Logger log = LoggerFactory.getLogger(OverdueJob.class);
    private final OverdueService overdueService;

    public OverdueJob(OverdueService overdueService) {
        this.overdueService = overdueService;
    }

    @Scheduled(cron = "${emi.overdue-job-cron:0 0 1 * * *}")
    public void run() {
        int count = overdueService.markOverdue(LocalDate.now());
        log.info("Overdue job finished: {} instalment(s) marked overdue", count);
    }
}
