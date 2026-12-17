package com.example.emi.repository;

import com.example.emi.entity.EmiPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface EmiPlanRepository extends JpaRepository<EmiPlan, Long> {

    /** JOIN FETCH loads plan + installments in one query (avoids the N+1 problem). */
    @Query("select p from EmiPlan p join fetch p.installments where p.id = :id")
    Optional<EmiPlan> findWithInstallmentsById(@Param("id") Long id);
}
