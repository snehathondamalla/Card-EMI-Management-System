package com.example.emi.repository;

import com.example.emi.entity.CardAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CardAccountRepository extends JpaRepository<CardAccount, Long> {

    /** Id of the customer who owns the account (used for access checks). */
    @Query("select a.customer.id from CardAccount a where a.id = :id")
    Optional<Long> findOwnerCustomerId(@Param("id") Long id);
}
