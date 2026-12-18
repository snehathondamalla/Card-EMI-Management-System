package com.example.emi.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "emi_installments",
       uniqueConstraints = @UniqueConstraint(columnNames = {"plan_id", "installmentNo"}),
       indexes = @Index(name = "idx_installment_status_due", columnList = "status, dueDate"))
public class EmiInstallment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id")
    private EmiPlan plan;

    @Column(nullable = false)
    private int installmentNo;

    @Column(nullable = false)
    private LocalDate dueDate;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal principalPart;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal interestPart;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private InstallmentStatus status = InstallmentStatus.PENDING;

    private LocalDate paidDate;

    /** One-time fee added when the instalment becomes OVERDUE. */
    @Column(name = "late_fee", nullable = false, precision = 15, scale = 2)
    private BigDecimal lateFee = BigDecimal.ZERO;

    /** Optimistic locking: a second concurrent payment of this instalment fails instead of double-paying. */
    @Version
    private Long version;

    protected EmiInstallment() { }

    public EmiInstallment(int installmentNo, LocalDate dueDate, BigDecimal principalPart,
                          BigDecimal interestPart, BigDecimal amount) {
        this.installmentNo = installmentNo;
        this.dueDate = dueDate;
        this.principalPart = principalPart;
        this.interestPart = interestPart;
        this.amount = amount;
    }

    public Long getId() { return id; }
    public EmiPlan getPlan() { return plan; }
    void setPlan(EmiPlan plan) { this.plan = plan; }
    public int getInstallmentNo() { return installmentNo; }
    public LocalDate getDueDate() { return dueDate; }
    public BigDecimal getPrincipalPart() { return principalPart; }
    public BigDecimal getInterestPart() { return interestPart; }
    public BigDecimal getAmount() { return amount; }
    public InstallmentStatus getStatus() { return status; }
    public void setStatus(InstallmentStatus status) { this.status = status; }
    public Long getVersion() { return version; }
    public BigDecimal getLateFee() { return lateFee; }
    public void setLateFee(BigDecimal lateFee) { this.lateFee = lateFee; }
    public LocalDate getPaidDate() { return paidDate; }
    public void setPaidDate(LocalDate paidDate) { this.paidDate = paidDate; }
}
