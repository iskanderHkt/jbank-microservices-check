package kg.ademity.user_service.account.service;

import jakarta.persistence.EntityNotFoundException;
import kg.ademity.user_service.account.dto.request.*;
import kg.ademity.user_service.account.dto.response.AccountLimitsResponse;
import kg.ademity.user_service.account.dto.response.AccountResponse;
import kg.ademity.user_service.account.dto.response.DebitCreditResponse;
import kg.ademity.user_service.account.entity.AccountLimits;
import kg.ademity.user_service.account.repo.AccountLimitsRepository;
import lombok.extern.slf4j.Slf4j;
import kg.ademity.user_service.account.entity.Account;
import kg.ademity.user_service.account.mapper.AccountMapper;
import kg.ademity.user_service.account.repo.AccountRepository;
import kg.ademity.user_service.user.entity.User;
import kg.ademity.user_service.user.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
public class AccountService {

    private final AccountRepository accountRepository;
    private final AccountLimitsRepository accountLimitsRepository;
    private final UserRepository userRepository;
    private final AccountMapper accountMapper;

    /**
     * Получить все счета пользователя
     */
    public List<AccountResponse> findByUserId(UUID userId) {
        return accountRepository.findActiveAccountsByUserId(userId)
                .stream()
                .map(accountMapper::from)
                .toList();
    }

    /**
     * Получить один счёт по ID
     */
    public AccountResponse findById(UUID accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountId));
        return accountMapper.from(account);
    }

    /**
     * Создать новый счёт для пользователя
     */
    @Transactional
    public AccountResponse create(UUID userId, AccountCreateRequest request) {
        // Проверяем что User существует
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));

        String accountNumber = accountRepository.nextAccountNumber();

        // Создаём Account
        Account account = Account.builder()
                .user(user)
                .accountNumber(accountNumber)
                .accountType(request.accountType())
                .balance(request.initialBalance() != null ? request.initialBalance() : BigDecimal.ZERO)
                .currency(request.currency())
                .isActive(true)
                .build();

        Account saved = accountRepository.save(account);

        createDefaultLimits(account);

        return accountMapper.from(saved);
    }

    /**
     * Пополнить счёт
     */
    @Transactional
    public AccountResponse deposit(UUID accountId, AccountDepositRequest request) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountId));
        ensureActive(account);

        // Используем бизнес-метод из Entity
        account.credit(request.amount());

        Account saved = accountRepository.save(account);
        return accountMapper.from(saved);
    }

    /**
     * Снять деньги со счёта
     */
    @Transactional
    public AccountResponse withdraw(UUID accountId, AccountWithdrawRequest request) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountId));
        ensureActive(account);

        // Используем бизнес-метод из Entity (проверка баланса внутри)
        account.debit(request.amount());

        Account saved = accountRepository.save(account);
        return accountMapper.from(saved);
    }

    /**
     * Удалить счёт
     */
    @Transactional
    public void delete(UUID accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new EntityNotFoundException("Account not found: " + accountId));

        if (account.getBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new IllegalStateException("Cannot delete account with non-zero balance");
        }

        accountRepository.delete(account);
    }

    private void ensureActive(Account account) {
        if (account.getIsActive().equals(Boolean.FALSE)) {
            throw new IllegalStateException("Account is inactive: " + account.getId());
        }
    }

    // ==================== INTERNAL API FOR FEIGN ====================

    /**
     * Check if account exists by ID
     */
    public boolean existsById(UUID accountId) {
        return accountRepository.existsById(accountId);
    }

    /**
     * Check if account is active
     */
    public boolean isActive(UUID accountId) {
        return accountRepository.findById(accountId)
                .map(Account::getIsActive)
                .orElse(false);
    }

    /**
     * Atomic debit - used by transaction-service via Feign
     */
    @Transactional
    public DebitCreditResponse debitAtomic(UUID accountId, DebitCreditRequest request) {
        if (!accountRepository.existsById(accountId)) {
            return new DebitCreditResponse(accountId, null, false, "Account not found");
        }

        int updated = accountRepository.debitAtomic(accountId, request.amount());
        if (updated == 0) {
            return new DebitCreditResponse(accountId, null, false, "Insufficient funds or account inactive");
        }

        Account account = accountRepository.findById(accountId).orElseThrow();
        log.info("Atomic debit {} from account {}", request.amount(), accountId);
        return new DebitCreditResponse(accountId, account.getBalance(), true, "Success");
    }

    /**
     * Atomic credit - used by transaction-service via Feign
     */
    @Transactional
    public DebitCreditResponse creditAtomic(UUID accountId, DebitCreditRequest request) {
        if (!accountRepository.existsById(accountId)) {
            return new DebitCreditResponse(accountId, null, false, "Account not found");
        }

        int updated = accountRepository.creditAtomic(accountId, request.amount());
        if (updated == 0) {
            return new DebitCreditResponse(accountId, null, false, "Account inactive");
        }

        Account account = accountRepository.findById(accountId).orElseThrow();
        log.info("Atomic credit {} to account {}", request.amount(), accountId);
        return new DebitCreditResponse(accountId, account.getBalance(), true, "Success");
    }


    // ==================== ACCOUNT LIMITS METHODS ====================

    public AccountLimitsResponse getLimits(UUID accountId) {
        AccountLimits limits = accountLimitsRepository.findByAccountId(accountId)
                .orElseThrow(() -> new EntityNotFoundException("Limits not found for account: " + accountId));

        return new AccountLimitsResponse(
                accountId,
                limits.getSingleTxLimit(),
                limits.getDailyLimit(),
                limits.getCurrency()
        );
    }

    @Transactional
    public AccountLimitsResponse updateLimits(UUID accountId, AccountLimitsUpdateRequest request) {
        AccountLimits limits = accountLimitsRepository.findByAccountId(accountId)
                .orElseThrow(() -> new EntityNotFoundException("Limits not found for account: " + accountId));

        limits.setSingleTxLimit(request.singleTxLimit());
        limits.setDailyLimit(request.dailyLimit());
        accountLimitsRepository.save(limits);
        return new AccountLimitsResponse(
                accountId,
                limits.getSingleTxLimit(),
                limits.getDailyLimit(),
                limits.getCurrency()
        );
    }

    private void createDefaultLimits(Account account) {
        AccountLimits limits = AccountLimits.builder()
                .account(account)
                .singleTxLimit(new BigDecimal("10000.00"))
                .dailyLimit(new BigDecimal("50000.00"))
                .currency(account.getCurrency())
                .build();

        accountLimitsRepository.save(limits);
    }
}
