package com.example.emi.dto;

import java.time.LocalDate;

public record OverdueJobResponse(LocalDate asOf, int markedOverdue) { }
