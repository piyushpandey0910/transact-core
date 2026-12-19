package com.banking.transactcore.service;

import com.banking.transactcore.repository.IdempotencyRecordRepository;
import org.springframework.stereotype.Service;
import com.banking.transactcore.entity.IdempotencyRecord;
import com.banking.transactcore.exception.IdempotencyConflictException;
import java.util.Optional;
import java.util.Map;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.banking.transactcore.entity.IdempotencyRecord;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Propagation;
import java.time.LocalDateTime;

@Service
public class IdempotencyService {

    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final ObjectMapper objectMapper;

    public IdempotencyService(
            IdempotencyRecordRepository idempotencyRecordRepository,
            ObjectMapper objectMapper) {

        this.idempotencyRecordRepository = idempotencyRecordRepository;
        this.objectMapper = objectMapper;
    }

    public String generateRequestHash(String requestData) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hashBytes = digest.digest(
                    requestData.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hashBytes);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm not available", exception);
        }
    }

    public Optional<IdempotencyRecord> checkExistingRequest(
            String idempotencyKey,
            String requestHash) {

        Optional<IdempotencyRecord> existingRecord =
                idempotencyRecordRepository.findByIdempotencyKey(idempotencyKey);

        if (existingRecord.isPresent()) {

            if (!existingRecord.get().getRequestHash().equals(requestHash)) {
                throw new IdempotencyConflictException(
                        "Idempotency key was already used with a different request");
            }
        }

        return existingRecord;
    }

    @Transactional
    public IdempotencyRecord saveRequest(
            String idempotencyKey,
            String requestHash,
            Object response) {

        try {
            IdempotencyRecord record = new IdempotencyRecord();
            record.setIdempotencyKey(idempotencyKey);
            record.setRequestHash(requestHash);
            record.setResponseBody(objectMapper.writeValueAsString(response));
            record.setCreatedAt(java.time.LocalDateTime.now());

            return idempotencyRecordRepository.save(record);

        } catch (JacksonException exception) {
            throw new IllegalStateException(
                    "Failed to serialize idempotency response", exception);
        }
    }

    public <T> T getStoredResponse(
            IdempotencyRecord record,
            Class<T> responseType) {

        try {
            return objectMapper.readValue(
                    record.getResponseBody(),
                    responseType
            );

        } catch (JacksonException exception) {
            throw new IllegalStateException(
                    "Failed to deserialize stored response", exception);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public IdempotencyRecord reserveKey(
            String idempotencyKey,
            String requestHash) {

        IdempotencyRecord record = new IdempotencyRecord();

        record.setIdempotencyKey(idempotencyKey);
        record.setRequestHash(requestHash);
        record.setStatus("PROCESSING");
        record.setCreatedAt(LocalDateTime.now());

        return idempotencyRecordRepository.saveAndFlush(record);
    }

    public boolean isDuplicateKey(Exception exception) {

        Throwable cause = exception;

        while (cause != null) {

            if (cause instanceof DataIntegrityViolationException) {
                return true;
            }

            cause = cause.getCause();
        }

        return false;
    }

    @Transactional
    public void completeRequest(Long recordId, Object response) {

        try {
            String responseBody = objectMapper.writeValueAsString(response);

            int updatedRows = idempotencyRecordRepository.updateCompletedRecord(
                    recordId,
                    responseBody,
                    "COMPLETED"
            );

            if (updatedRows != 1) {
                throw new IllegalStateException(
                        "Failed to complete idempotency record");
            }

        } catch (JacksonException exception) {
            throw new IllegalStateException(
                    "Failed to serialize transaction response", exception);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failRequest(Long recordId, String errorMessage) {

        try {
            String responseBody = objectMapper.writeValueAsString(
                    Map.of(
                            "status", "FAILED",
                            "message", errorMessage
                    )
            );

            int updatedRows = idempotencyRecordRepository.updateFailedRecord(
                    recordId,
                    responseBody
            );

            if (updatedRows != 1) {
                throw new IllegalStateException(
                        "Failed to update idempotency record");
            }

        } catch (JacksonException exception) {
            throw new IllegalStateException(
                    "Failed to serialize failure response", exception);
        }
    }

    public IdempotencyRecord getExistingRecord(String idempotencyKey) {
        return idempotencyRecordRepository
                .findByIdempotencyKey(idempotencyKey)
                .orElse(null);
    }
}