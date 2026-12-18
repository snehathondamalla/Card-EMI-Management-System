package com.example.emi.repository;

import com.example.emi.entity.EmiInstallment;
import com.example.emi.entity.InstallmentStatus;
import com.example.emi.entity.PlanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EmiInstallmentRepository extends JpaRepository<EmiInstallment, Long> {

    /** Loads instalment, its plan and the card account in one query. */
    @Query("select i from EmiInstallment i join fetch i.plan p join fetch p.account where i.id = :id")
    Optional<EmiInstallment> findWithPlanAndAccountById(@Param("id") Long id);

    /** True if any EARLIER instalment of the same plan is not yet paid. */
    boolean existsByPlanIdAndInstallmentNoLessThanAndStatusNot(Long planId, int installmentNo, InstallmentStatus status);

    long countByPlanIdAndStatusNot(Long planId, InstallmentStatus status);

    /** Unpaid instalments past their due date, in plans that are still ACTIVE. */
    @Query("select i from EmiInstallment i join i.plan p "
         + "where i.status = :status and i.dueDate < :asOf and p.status = :planStatus")
    List<EmiInstallment> findDueForOverdue(@Param("status") InstallmentStatus status,
                                           @Param("asOf") LocalDate asOf,
                                           @Param("planStatus") PlanStatus planStatus);

    /** Id of the customer who owns the instalment (used for access checks). */
    @Query("select i.plan.account.customer.id from EmiInstallment i where i.id = :id")
    Optional<Long> findOwnerCustomerId(@Param("id") Long id);
}
