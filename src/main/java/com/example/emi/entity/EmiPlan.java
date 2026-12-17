package com.example.emi.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "emi_plans")
public class EmiPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private CardAccount account;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal principal;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal annualRate;

    @Column(nullable = false)
    private int tenureMonths;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal emiAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PlanStatus status = PlanStatus.ACTIVE;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    // mappedBy => the EmiInstallment.plan field owns the foreign key
    @OneToMany(mappedBy = "plan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("installmentNo ASC")
    private List<EmiInstallment> installments = new ArrayList<>();

    protected EmiPlan() { }

    public EmiPlan(CardAccount account, BigDecimal principal, BigDecimal annualRate,
                   int tenureMonths, BigDecimal emiAmount) {
        this.account = account;
        this.principal = principal;
        this.annualRate = annualRate;
        this.tenureMonths = tenureMonths;
        this.emiAmount = emiAmount;
    }

    /** Keeps both sides of the bidirectional relationship in sync. */
    public void addInstallment(EmiInstallment installment) {
        installments.add(installment);
        installment.setPlan(this);
    }

    public Long getId() { return id; }
    public CardAccount getAccount() { return account; }
    public BigDecimal getPrincipal() { return principal; }
    public BigDecimal getAnnualRate() { return annualRate; }
    public int getTenureMonths() { return tenureMonths; }
    public BigDecimal getEmiAmount() { return emiAmount; }
    public PlanStatus getStatus() { return status; }
    public void setStatus(PlanStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<EmiInstallment> getInstallments() { return installments; }
}
