package kg.ademity.transaction_service.transaction.service;

import kg.ademity.transaction_service.transaction.client.AccountClient;
import kg.ademity.transaction_service.transaction.client.dto.DebitCreditRequest;
import kg.ademity.transaction_service.transaction.client.dto.DebitCreditResponse;
import kg.ademity.transaction_service.fraud.exception.TransactionBlockedException;
import kg.ademity.transaction_service.fraud.model.FraudCheckResult;
import kg.ademity.transaction_service.fraud.model.FraudDecision;
import kg.ademity.transaction_service.fraud.service.FraudDetectionService;
import kg.ademity.transaction_service.transaction.dto.request.TransactionDepositRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransactionWithdrawRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransferRequest;
import kg.ademity.transaction_service.transaction.dto.response.TransactionResponse;
import kg.ademity.transaction_service.transaction.entity.Transaction;
import kg.ademity.transaction_service.transaction.entity.TransactionStatus;
import kg.ademity.transaction_service.transaction.entity.TransactionType;
import kg.ademity.transaction_service.transaction.exception.AccountNotFoundException;
import kg.ademity.transaction_service.transaction.exception.InsufficientFundsException;
import kg.ademity.transaction_service.transaction.exception.SameAccountTransferException;
import kg.ademity.transaction_service.transaction.mapper.TransactionMapper;
import kg.ademity.transaction_service.transaction.repo.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import kg.ademity.transaction_service.transaction.dto.request.TransactionFilterRequest;
import kg.ademity.transaction_service.transaction.exception.TransactionNotFoundException;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class TransactionServiceImpl implements TransactionService {

    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final AccountClient accountClient;  // Feign вместо прямого Repository
    private final FraudDetectionService fraudDetectionService;

    @Override
    @Transactional
    public TransactionResponse transfer(TransferRequest request) {
        log.info("Processing transfer: {} -> {}, amount: {}",
                request.fromAccountId(), request.toAccountId(), request.amount());

        // Валидация: нельзя переводить самому себе
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new SameAccountTransferException();
        }

        // Проверка существования счетов через Feign
        validateAccountExists(request.fromAccountId());
        validateAccountExists(request.toAccountId());
        validateAccountActive(request.fromAccountId());
        validateAccountActive(request.toAccountId());

        // Генерируем ID транзакции заранее для fraud check
        UUID transactionId = UUID.randomUUID();

        // FRAUD CHECK
        FraudCheckResult fraudResult = fraudDetectionService.checkTransaction(
                transactionId,
                request.fromAccountId(),
                request.toAccountId(),
                request.amount()
        );

        if (fraudResult.decision() == FraudDecision.BLOCKED) {
            // Сохраняем транзакцию как BLOCKED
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

        // Если MANUAL_REVIEW - пока пропускаем (можно добавить логику позже)
        // В production: создавать транзакцию в статусе PENDING_REVIEW

        // Атомарное списание через Feign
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

        // Атомарное пополнение через Feign
        DebitCreditResponse creditResult = accountClient.credit(
                request.toAccountId(),
                new DebitCreditRequest(request.amount())
        );

        if (!creditResult.success()) {
            // Rollback: возвращаем деньги на исходный счёт
            log.error("Credit failed, rolling back debit for account {}", request.fromAccountId());
            accountClient.credit(request.fromAccountId(), new DebitCreditRequest(request.amount()));
            throw new RuntimeException("Failed to credit account: " + creditResult.message());
        }

        // Создаём запись о транзакции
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
}