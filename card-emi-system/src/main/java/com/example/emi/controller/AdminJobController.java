package com.example.emi.controller;

import com.example.emi.dto.OverdueJobResponse;
import com.example.emi.service.OverdueService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** Manual trigger for the overdue job, handy for testing with a future date. Will be ADMIN-only after the security phase. */
@RestController
@RequestMapping("/admin/jobs")
public class AdminJobController {

    private final OverdueService overdueService;

    public AdminJobController(OverdueService overdueService) {
        this.overdueService = overdueService;
    }

    @PostMapping("/overdue")
    public OverdueJobResponse runOverdue(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        LocalDate date = asOf != null ? asOf : LocalDate.now();
        return new OverdueJobResponse(date, overdueService.markOverdue(date));
    }
}
