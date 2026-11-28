package com.banking.transactcore.service;

import com.banking.transactcore.entity.Transaction;
import com.banking.transactcore.entity.TransactionAudit;
import com.banking.transactcore.repository.TransactionAuditRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransactionAuditService {

    private final TransactionAuditRepository transactionAuditRepository;

    public TransactionAuditService(TransactionAuditRepository transactionAuditRepository) {
        this.transactionAuditRepository = transactionAuditRepository;
    }

    @Transactional
    public void logEvent(Transaction transaction, String eventType, String details) {

        TransactionAudit audit = new TransactionAudit();
        audit.setTransaction(transaction);
        audit.setEventType(eventType);
        audit.setDetails(details);

        transactionAuditRepository.save(audit);
    }
}