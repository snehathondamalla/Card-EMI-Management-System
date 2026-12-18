package com.example.emi.dto;

import com.example.emi.entity.PlanStatus;
import java.math.BigDecimal;

public record ForeclosureResponse(Long planId, BigDecimal outstandingPrincipal, BigDecimal foreclosureCharge,
                                  BigDecimal lateFees, BigDecimal totalPayable, int installmentsAffected,
                                  PlanStatus planStatus) { }
