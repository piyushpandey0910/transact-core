package com.banking.transactcore.repository;

import com.banking.transactcore.entity.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface IdempotencyRecordRepository
        extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByIdempotencyKey(String idempotencyKey);

    @Modifying
    @Query("""
    UPDATE IdempotencyRecord i
    SET i.responseBody = :responseBody,
        i.status = :status
    WHERE i.id = :id
""")
    int updateCompletedRecord(
            @Param("id") Long id,
            @Param("responseBody") String responseBody,
            @Param("status") String status
    );

    @Modifying
    @Query("""
    UPDATE IdempotencyRecord i
    SET i.responseBody = :responseBody,
        i.status = 'FAILED'
    WHERE i.id = :id
      AND i.status = 'PROCESSING'
""")
    int updateFailedRecord(
            @Param("id") Long id,
            @Param("responseBody") String responseBody
    );
}