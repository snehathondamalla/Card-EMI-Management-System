package com.example.emi.controller;

import com.example.emi.dto.PaymentResponse;
import com.example.emi.service.PaymentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/emi/installments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /** 201 for a new payment, 200 when the same Idempotency-Key is replayed. */
    @PreAuthorize("@ownership.canAccessInstallment(authentication, #id)")
    @PostMapping("/{id}/pay")
    public ResponseEntity<PaymentResponse> pay(@PathVariable Long id,
                                               @RequestHeader("Idempotency-Key") String idempotencyKey) {
        PaymentResponse response = paymentService.pay(id, idempotencyKey);
        return ResponseEntity.status(response.replayed() ? HttpStatus.OK : HttpStatus.CREATED).body(response);
    }
}
