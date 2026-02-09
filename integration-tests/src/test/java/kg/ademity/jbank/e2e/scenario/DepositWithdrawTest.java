package kg.ademity.jbank.e2e.scenario;

import kg.ademity.jbank.e2e.dto.AccountDto;
import kg.ademity.jbank.e2e.dto.TransactionDto;
import kg.ademity.jbank.e2e.dto.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Deposit & Withdraw via Transaction Service E2E Tests")
class DepositWithdrawTest extends BaseTest {

    private UserDto user;
    private AccountDto account;

    @BeforeEach
    void setUp() {
        user = userClient.createUser(uniqueUsername("depwith"));
        account = accountClient.createCheckingAccount(user.id());

        log.info("Test setup: user {} with account {}", user.username(), account.accountNumber());
    }

    @Test
    @DisplayName("Should deposit via transaction service")
    void deposit_shouldCreateTransactionAndUpdateBalance() {
        // When
        TransactionDto transaction = transactionClient.deposit(account.id(), 1500.00);

        // Then
        assertThat(transaction).isNotNull();
        assertThat(transaction.id()).isNotNull();
        assertThat(transaction.type()).isEqualTo("DEPOSIT");
        assertThat(transaction.status()).isEqualTo("COMPLETED");
        assertThat(transaction.amount()).isEqualByComparingTo(new BigDecimal("1500.00"));
        assertThat(transaction.toAccountId()).isEqualTo(account.id());
        assertThat(transaction.fromAccountId()).isNull();

        // Verify balance
        AccountDto updated = accountClient.getAccount(account.id());
        assertThat(updated.balance()).isEqualByComparingTo(new BigDecimal("1500.00"));

        log.info("Deposit transaction {} created, balance: {}", transaction.id(), updated.balance());
    }

    @Test
    @DisplayName("Should withdraw via transaction service")
    void withdraw_shouldCreateTransactionAndUpdateBalance() {
        // Given
        transactionClient.deposit(account.id(), 2000.00);

        // When
        TransactionDto transaction = transactionClient.withdraw(account.id(), 800.00);

        // Then
        assertThat(transaction.type()).isEqualTo("WITHDRAWAL");
        assertThat(transaction.status()).isEqualTo("COMPLETED");
        assertThat(transaction.amount()).isEqualByComparingTo(new BigDecimal("800.00"));
        assertThat(transaction.fromAccountId()).isEqualTo(account.id());
        assertThat(transaction.toAccountId()).isNull();

        // Verify balance
        AccountDto updated = accountClient.getAccount(account.id());
        assertThat(updated.balance()).isEqualByComparingTo(new BigDecimal("1200.00"));

        log.info("Withdrawal transaction {} created, balance: {}", transaction.id(), updated.balance());
    }

    @Test
    @DisplayName("Should fail withdrawal with insufficient funds via transaction service")
    void withdraw_insufficientFunds_shouldFail() {
        // Given
        transactionClient.deposit(account.id(), 100.00);

        // When
        var response = transactionClient.withdrawRaw(account.id(), new BigDecimal("500.00"));

        // Then
        assertThat(response.statusCode()).isEqualTo(400);

        // Balance unchanged
        AccountDto unchanged = accountClient.getAccount(account.id());
        assertThat(unchanged.balance()).isEqualByComparingTo(new BigDecimal("100.00"));

        log.info("Withdrawal correctly rejected: {}", response.body());
    }

    @Test
    @DisplayName("Should handle mixed deposit/withdraw sequence")
    void mixedOperations_shouldMaintainCorrectBalance() {
        // When
        transactionClient.deposit(account.id(), 1000.00);   // 1000
        transactionClient.withdraw(account.id(), 200.00);   // 800
        transactionClient.deposit(account.id(), 500.00);    // 1300
        transactionClient.withdraw(account.id(), 100.00);   // 1200
        transactionClient.deposit(account.id(), 300.00);    // 1500

        // Then
        AccountDto finalState = accountClient.getAccount(account.id());
        assertThat(finalState.balance()).isEqualByComparingTo(new BigDecimal("1500.00"));

        log.info("Final balance after mixed operations: {}", finalState.balance());
    }

    @Test
    @DisplayName("Should create fetchable transaction records for deposit/withdraw")
    void transactions_shouldBeFetchable() {
        // When
        TransactionDto deposit = transactionClient.deposit(account.id(), 1000.00);
        TransactionDto withdraw = transactionClient.withdraw(account.id(), 300.00);

        // Then
        TransactionDto fetchedDeposit = transactionClient.getTransaction(deposit.id());
        TransactionDto fetchedWithdraw = transactionClient.getTransaction(withdraw.id());

        assertThat(fetchedDeposit.type()).isEqualTo("DEPOSIT");
        assertThat(fetchedWithdraw.type()).isEqualTo("WITHDRAWAL");

        log.info("Both deposit {} and withdraw {} transactions are fetchable",
                deposit.id(), withdraw.id());
    }
}
