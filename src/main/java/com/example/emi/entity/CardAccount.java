package com.example.emi.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "card_accounts")
public class CardAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal creditLimit;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal availableLimit;

    /** Optimistic locking: a concurrent update to the same row fails instead of overwriting. */
    @Version
    private Long version;

    protected CardAccount() { }

    public CardAccount(Customer customer, BigDecimal creditLimit) {
        this.customer = customer;
        this.creditLimit = creditLimit;
        this.availableLimit = creditLimit;
    }

    public Long getId() { return id; }
    public Customer getCustomer() { return customer; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public BigDecimal getAvailableLimit() { return availableLimit; }
    public void setAvailableLimit(BigDecimal availableLimit) { this.availableLimit = availableLimit; }
    public Long getVersion() { return version; }
}
