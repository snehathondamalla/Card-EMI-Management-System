package com.example.emi.controller;

import com.example.emi.dto.ForeclosureResponse;
import com.example.emi.service.ForeclosureService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/emi/plans")
public class ForeclosureController {

    private final ForeclosureService foreclosureService;

    public ForeclosureController(ForeclosureService foreclosureService) {
        this.foreclosureService = foreclosureService;
    }

    @PreAuthorize("@ownership.canAccessPlan(authentication, #id)")
    @GetMapping("/{id}/foreclosure-quote")
    public ForeclosureResponse quote(@PathVariable Long id) {
        return foreclosureService.quote(id);
    }

    @PreAuthorize("@ownership.canAccessPlan(authentication, #id)")
    @PostMapping("/{id}/foreclose")
    public ForeclosureResponse foreclose(@PathVariable Long id) {
        return foreclosureService.foreclose(id);
    }
}
