package com.example.emi.controller;

import com.example.emi.dto.CreatePlanRequest;
import com.example.emi.dto.PlanResponse;
import com.example.emi.service.EmiPlanService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/emi/plans")
public class EmiPlanController {

    private final EmiPlanService service;

    public EmiPlanController(EmiPlanService service) {
        this.service = service;
    }

    @PreAuthorize("@ownership.canAccessAccount(authentication, #request.accountId())")
    @PostMapping
    public ResponseEntity<PlanResponse> create(@Valid @RequestBody CreatePlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createPlan(request));
    }

    @PreAuthorize("@ownership.canAccessPlan(authentication, #id)")
    @GetMapping("/{id}/schedule")
    public PlanResponse schedule(@PathVariable Long id) {
        return service.getSchedule(id);
    }
}
