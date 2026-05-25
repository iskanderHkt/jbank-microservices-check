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
import kg.ademity.transaction_service.transaction.dto.request.TransactionDepositRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransactionWithdrawRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransferRequest;
import kg.ademity.transaction_service.transaction.dto.response.AccountLimitsResponse;
import kg.ademity.transaction_service.transaction.dto.response.TransactionResponse;
import kg.ademity.transaction_service.transaction.entity.Transaction;
import kg.ademity.transaction_service.transaction.entity.TransactionStatus;
import kg.ademity.transaction_service.transaction.entity.TransactionType;
import kg.ademity.transaction_service.transaction.exception.*;
import kg.ademity.transaction_service.transaction.mapper.TransactionMapper;
import kg.ademity.transaction_service.transaction.repo.TransactionRepository;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.instrumentation.annotations.WithSpan;
import io.opentelemetry.instrumentation.annotations.SpanAttribute;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import kg.ademity.transaction_service.transaction.dto.request.TransactionFilterRequest;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final AccountClient accountClient;
    private final FraudClient fraudClient;
    private final DailyLimitTracker dailyLimitTracker;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final TransferProcessor transferProcessor;

    // Days for average calculation (should match fraud-service config)
    private static final int UNUSUAL_AMOUNT_DAYS = 30;

    @Override
    @Transactional
    @WithSpan("transfer.initiate")
    public TransactionResponse initiateTransfer(TransferRequest request) {
        log.info("Initiating async transfer: {} -> {}, amount: {}",
                request.fromAccountId(), request.toAccountId(), request.amount());

        // Fast validation: cannot transfer to self
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new SameAccountTransferException();
        }

        // Check account existence and status
        validateAccountExists(request.fromAccountId());
        validateAccountExists(request.toAccountId());
        validateAccountActive(request.fromAccountId());
        validateAccountActive(request.toAccountId());

        // Check limits synchronously (fast-fail)
        checkLimits(request.fromAccountId(), request.amount());

        // Save PENDING transaction
        UUID transactionId = UUID.randomUUID();
        Transaction transaction = Transaction.builder()
                .id(transactionId)
                .fromAccountId(request.fromAccountId())
                .toAccountId(request.toAccountId())
                .amount(request.amount())
                .type(TransactionType.TRANSFER)
                .status(TransactionStatus.PENDING)
                .description(request.description())
                .build();

        Transaction saved = transactionRepository.save(transaction);

        Span.current().setAttribute("transaction.id", transactionId.toString());
        Span.current().setAttribute("transaction.amount", request.amount().doubleValue());

        // Save outbox event in same transaction
        saveToOutbox(saved, "transaction.initiated");

        log.info("Transfer initiated: {}, triggering async processing", saved.getId());

        // Trigger async processing AFTER transaction commits (so the row is visible)
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                transferProcessor.processAsync(transactionId);
            }
        });

        return transactionMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public TransactionResponse transfer(TransferRequest request) {
        log.info("Processing transfer: {} -> {}, amount: {}",
                request.fromAccountId(), request.toAccountId(), request.amount());

        // Validation: cannot transfer to self
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new SameAccountTransferException();
        }

        // Check account existence via Feign
        validateAccountExists(request.fromAccountId());
        validateAccountExists(request.toAccountId());
        validateAccountActive(request.fromAccountId());
        validateAccountActive(request.toAccountId());
        checkLimits(request.fromAccountId(), request.amount());

        // Generate transaction ID before fraud check
        UUID transactionId = UUID.randomUUID();
        LocalDateTime now = LocalDateTime.now();

        // Compute data for fraud-service (it doesn't have access to our repository)
        boolean isNewRecipient = !transactionRepository.existsPreviousTransfer(
                request.fromAccountId(), request.toAccountId());

        BigDecimal averageAmount = transactionRepository.calculateAverageTransferAmount(
                request.fromAccountId(), now.minusDays(UNUSUAL_AMOUNT_DAYS));

        // FRAUD CHECK via Feign
        FraudCheckRequest fraudRequest = new FraudCheckRequest(
                transactionId,
                request.fromAccountId(),
                request.toAccountId(),
                request.amount(),
                isNewRecipient,
                averageAmount,
                now
        );

        FraudCheckResponse fraudResult = fraudClient.checkTransaction(fraudRequest);

        if (fraudResult.decision() == FraudCheckResponse.FraudDecision.BLOCKED) {
            // Save transaction as BLOCKED
            Transaction blockedTx = Transaction.builder()
                    .id(transactionId)
                    .fromAccountId(request.fromAccountId())
                    .toAccountId(request.toAccountId())
                    .amount(request.amount())
                    .type(TransactionType.TRANSFER)
                    .status(TransactionStatus.BLOCKED)
                    .description(request.description())
                    .build();
            transactionRepository.save(blockedTx);

            throw new TransactionBlockedException(fraudResult);
        }

        // If MANUAL_REVIEW - allow for now (can add PENDING_REVIEW status later)

        // Atomic debit via Feign
        DebitCreditResponse debitResult = accountClient.debit(
                request.fromAccountId(),
                new DebitCreditRequest(request.amount())
        );

        if (!debitResult.success()) {
            throw new InsufficientFundsException(
                    request.fromAccountId(),
                    request.amount(),
                    accountClient.getAccount(request.fromAccountId()).balance());
        }

        // Atomic credit via Feign
        DebitCreditResponse creditResult = accountClient.credit(
                request.toAccountId(),
                new DebitCreditRequest(request.amount())
        );

        if (!creditResult.success()) {
            // Rollback: return money to source account
            log.error("Credit failed, rolling back debit for account {}", request.fromAccountId());
            accountClient.credit(request.fromAccountId(), new DebitCreditRequest(request.amount()));
            throw new RuntimeException("Failed to credit account: " + creditResult.message());
        }

        // Create transaction record
        Transaction transaction = Transaction.builder()
                .id(transactionId)
                .fromAccountId(request.fromAccountId())
                .toAccountId(request.toAccountId())
                .amount(request.amount())
                .type(TransactionType.TRANSFER)
                .status(TransactionStatus.COMPLETED)
                .description(request.description())
                .completedAt(LocalDateTime.now())
                .build();

        Transaction saved = transactionRepository.save(transaction);
        log.info("Transfer completed: {}", saved.getId());

        dailyLimitTracker.increment(request.fromAccountId(), request.amount());

        return transactionMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public TransactionResponse deposit(TransactionDepositRequest request) {
        log.info("Processing deposit to {}, amount: {}", request.toAccountId(), request.amount());

        validateAccountExists(request.toAccountId());
        validateAccountActive(request.toAccountId());

        DebitCreditResponse creditResult = accountClient.credit(
                request.toAccountId(),
                new DebitCreditRequest(request.amount())
        );

        if (!creditResult.success()) {
            throw new RuntimeException("Failed to deposit: " + creditResult.message());
        }

        Transaction transaction = Transaction.builder()
                .id(UUID.randomUUID())
                .fromAccountId(null)
                .toAccountId(request.toAccountId())
                .amount(request.amount())
                .type(TransactionType.DEPOSIT)
                .status(TransactionStatus.COMPLETED)
                .description(request.description())
                .completedAt(LocalDateTime.now())
                .build();

        Transaction saved = transactionRepository.save(transaction);
        log.info("Deposit completed: {}", saved.getId());

        return transactionMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public TransactionResponse withdraw(TransactionWithdrawRequest request) {
        log.info("Processing withdrawal from {}, amount: {}", request.fromAccountId(), request.amount());

        validateAccountExists(request.fromAccountId());
        validateAccountActive(request.fromAccountId());
        checkLimits(request.fromAccountId(), request.amount());

        DebitCreditResponse debitResult = accountClient.debit(
                request.fromAccountId(),
                new DebitCreditRequest(request.amount())
        );

        if (!debitResult.success()) {
            throw new InsufficientFundsException(
                    request.fromAccountId(),
                    request.amount(),
                    accountClient.getAccount(request.fromAccountId()).balance());
        }

        Transaction transaction = Transaction.builder()
                .id(UUID.randomUUID())
                .fromAccountId(request.fromAccountId())
                .toAccountId(null)
                .amount(request.amount())
                .type(TransactionType.WITHDRAWAL)
                .status(TransactionStatus.COMPLETED)
                .description(request.description())
                .completedAt(LocalDateTime.now())
                .build();

        Transaction saved = transactionRepository.save(transaction);
        log.info("Withdrawal completed: {}", saved.getId());

        dailyLimitTracker.increment(request.fromAccountId(), request.amount());

        return transactionMapper.toResponse(saved);
    }

    @Override
    public TransactionResponse findById(UUID id) {
        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new TransactionNotFoundException("Transaction not found: " + id));
        return transactionMapper.toResponse(transaction);
    }

    @Override
    public Page<TransactionResponse> findByAccountId(UUID accountId, Pageable pageable) {
        return transactionRepository.findByAccountId(accountId, pageable)
                .map(transactionMapper::toResponse);
    }

    @Override
    public Page<TransactionResponse> findWithFilters(TransactionFilterRequest filter) {
        Pageable pageable = PageRequest.of(
                filter.page() != null ? filter.page() : 0,
                filter.size() != null ? filter.size() : 20,
                Sort.by("createdAt").descending()
        );
        return transactionRepository.findWithFilters(
                filter.accountId(),
                filter.type(),
                filter.status(),
                filter.dateFrom(),
                filter.dateTo(),
                pageable
        ).map(transactionMapper::toResponse);
    }

    void saveToOutbox(Transaction transaction, String eventType) {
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
            log.debug("Outbox event saved: {} for transaction {}", eventType, transaction.getId());
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize transaction event", e);
        }
    }

    private void validateAccountExists(UUID accountId) {
        if (!accountClient.existsById(accountId)) {
            throw new AccountNotFoundException("Account not found: " + accountId);
        }
    }

    private void validateAccountActive(UUID accountId) {
        if (!accountClient.isActive(accountId)) {
            throw new IllegalStateException("Account is inactive: " + accountId);
        }
    }

    void checkLimits(UUID accountId, BigDecimal amount) {
        AccountLimitsResponse limits = accountClient.getLimits(accountId);
        if (limits == null) {
            log.warn("Could not fetch limits for account {}, skipping limit check", accountId);
            return; // fail-open если user-service недоступен
        }

        // 1. Проверка single_tx_limit
        if (amount.compareTo(limits.singleTxLimit()) > 0) {
            throw new LimitExceededException(accountId, amount, limits.singleTxLimit());
        }

        // 2. Проверка daily_limit
        BigDecimal dailySpent = dailyLimitTracker.getDailySpent(accountId);
        if (dailySpent.add(amount).compareTo(limits.dailyLimit()) > 0) {
            throw new DailyLimitExceededException(accountId, dailySpent, amount, limits.dailyLimit());
        }
    }
}
