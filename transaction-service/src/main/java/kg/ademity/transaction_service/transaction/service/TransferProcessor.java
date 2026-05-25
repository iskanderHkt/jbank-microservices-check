package kg.ademity.transaction_service.transaction.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import kg.ademity.transaction_service.outbox.entity.OutboxEvent;
import kg.ademity.transaction_service.outbox.repo.OutboxRepository;
import kg.ademity.transaction_service.transaction.client.AccountClient;
import kg.ademity.transaction_service.transaction.client.dto.DebitCreditRequest;
import kg.ademity.transaction_service.transaction.client.dto.DebitCreditResponse;
import kg.ademity.transaction_service.transaction.client.fraud.FraudCheckRequest;
import kg.ademity.transaction_service.transaction.client.fraud.FraudCheckResponse;
import kg.ademity.transaction_service.transaction.client.fraud.FraudClient;
import kg.ademity.transaction_service.transaction.dto.TransactionEvent;
import kg.ademity.transaction_service.transaction.entity.Transaction;
import kg.ademity.transaction_service.transaction.entity.TransactionStatus;
import kg.ademity.transaction_service.transaction.repo.TransactionRepository;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class TransferProcessor {

    private final TransactionRepository transactionRepository;
    private final AccountClient accountClient;
    private final FraudClient fraudClient;
    private final DailyLimitTracker dailyLimitTracker;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    private static final int UNUSUAL_AMOUNT_DAYS = 30;

    @Async
    @Transactional
    @WithSpan("transfer.processing")
    public void processAsync(UUID transactionId) {
        log.info("Async processing started for transaction: {}", transactionId);
        Span span = Span.current();
        span.setAttribute("transaction.id", transactionId.toString());

        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalStateException("Transaction not found: " + transactionId));

        try {
            LocalDateTime now = LocalDateTime.now();

            // Fraud check
            boolean isNewRecipient = !transactionRepository.existsPreviousTransfer(
                    tx.getFromAccountId(), tx.getToAccountId());

            BigDecimal averageAmount = transactionRepository.calculateAverageTransferAmount(
                    tx.getFromAccountId(), now.minusDays(UNUSUAL_AMOUNT_DAYS));

            FraudCheckRequest fraudRequest = new FraudCheckRequest(
                    transactionId,
                    tx.getFromAccountId(),
                    tx.getToAccountId(),
                    tx.getAmount(),
                    isNewRecipient,
                    averageAmount,
                    now
            );

            FraudCheckResponse fraudResult = fraudClient.checkTransaction(fraudRequest);
            span.setAttribute("fraud.decision", fraudResult.decision().name());

            if (fraudResult.decision() == FraudCheckResponse.FraudDecision.BLOCKED) {
                tx.setStatus(TransactionStatus.BLOCKED);
                transactionRepository.save(tx);
                saveOutboxEvent(tx, "transaction.blocked");
                span.setAttribute("transaction.status", "BLOCKED");
                log.info("Transaction {} blocked by fraud detection", transactionId);
                return;
            }

            // Debit source account
            DebitCreditResponse debitResult = accountClient.debit(
                    tx.getFromAccountId(),
                    new DebitCreditRequest(tx.getAmount())
            );

            if (!debitResult.success()) {
                tx.setStatus(TransactionStatus.FAILED);
                transactionRepository.save(tx);
                saveOutboxEvent(tx, "transaction.failed");
                log.info("Transaction {} failed: insufficient funds", transactionId);
                return;
            }

            // Credit target account
            DebitCreditResponse creditResult = accountClient.credit(
                    tx.getToAccountId(),
                    new DebitCreditRequest(tx.getAmount())
            );

            if (!creditResult.success()) {
                // Rollback debit
                log.error("Credit failed for tx {}, rolling back debit", transactionId);
                accountClient.credit(tx.getFromAccountId(), new DebitCreditRequest(tx.getAmount()));
                tx.setStatus(TransactionStatus.FAILED);
                transactionRepository.save(tx);
                saveOutboxEvent(tx, "transaction.failed");
                return;
            }

            // Success
            tx.setStatus(TransactionStatus.COMPLETED);
            tx.setCompletedAt(LocalDateTime.now());
            transactionRepository.save(tx);
            saveOutboxEvent(tx, "transaction.completed");

            dailyLimitTracker.increment(tx.getFromAccountId(), tx.getAmount());
            span.setAttribute("transaction.status", "COMPLETED");

            log.info("Transaction {} completed successfully", transactionId);

        } catch (Exception e) {
            log.error("Error processing transaction {}: {}", transactionId, e.getMessage(), e);
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, e.getMessage());
            span.setAttribute("transaction.status", "FAILED");
            tx.setStatus(TransactionStatus.FAILED);
            transactionRepository.save(tx);
            saveOutboxEvent(tx, "transaction.failed");
        }
    }

    private void saveOutboxEvent(Transaction transaction, String eventType) {
        try {
            TransactionEvent event = TransactionEvent.from(transaction);
            String payload = objectMapper.writeValueAsString(event);

            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .id(UUID.randomUUID())
                    .aggregateType("Transaction")
                    .aggregateId(transaction.getId())
                    .eventType(eventType)
                    .payload(payload)
                    .build();

            outboxRepository.save(outboxEvent);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize outbox event for transaction {}", transaction.getId(), e);
        }
    }
}
