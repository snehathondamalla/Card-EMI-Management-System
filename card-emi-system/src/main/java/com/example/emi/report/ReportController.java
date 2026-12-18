package com.example.emi.report;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/** ADMIN only: the /admin/** rule in SecurityConfig protects every method here. */
@RestController
@RequestMapping("/admin/reports")
public class ReportController {

    private final ReportRepository reports;

    public ReportController(ReportRepository reports) {
        this.reports = reports;
    }

    @GetMapping("/overdue")
    public List<ReportRows.Overdue> overdue(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        return reports.overdue(asOf != null ? asOf : LocalDate.now());
    }

    @GetMapping("/outstanding")
    public List<ReportRows.Outstanding> outstanding() {
        return reports.outstanding();
    }

    @GetMapping("/monthly-collections")
    public List<ReportRows.MonthlyCollection> monthlyCollections() {
        return reports.monthlyCollections();
    }

    @GetMapping("/top-defaulters")
    public List<ReportRows.Defaulter> topDefaulters() {
        return reports.topDefaulters();
    }
}
