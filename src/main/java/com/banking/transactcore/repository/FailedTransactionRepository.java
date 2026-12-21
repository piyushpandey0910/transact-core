package com.banking.transactcore.repository;

import com.banking.transactcore.entity.FailedTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FailedTransactionRepository
        extends JpaRepository<FailedTransaction, Long> {

    @Query("""
            SELECT f
            FROM FailedTransaction f
            JOIN FETCH f.transaction t
            LEFT JOIN FETCH t.sourceAccount
            LEFT JOIN FETCH t.destinationAccount
            WHERE f.failureReason = :failureReason
            """)
    List<FailedTransaction> findWithTransactionByFailureReason(
            @Param("failureReason") String failureReason);
}