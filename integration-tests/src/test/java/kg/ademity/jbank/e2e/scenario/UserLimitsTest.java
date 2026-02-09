package kg.ademity.jbank.e2e.scenario;

import kg.ademity.jbank.e2e.dto.AccountDto;
import kg.ademity.jbank.e2e.dto.AccountLimitsDto;
import kg.ademity.jbank.e2e.dto.TransactionDto;
import kg.ademity.jbank.e2e.dto.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("User Limits E2E Tests - Single Transaction & Daily Limits")
class UserLimitsTest extends BaseTest {

    private UserDto sender;
    private UserDto receiver;
    private AccountDto senderAccount;
    private AccountDto receiverAccount;

    @BeforeEach
    void setUp() {
        sender = userClient.createUser(uniqueUsername("limit_sender"));
        receiver = userClient.createUser(uniqueUsername("limit_receiver"));

        senderAccount = accountClient.createCheckingAccount(sender.id());
        receiverAccount = accountClient.createCheckingAccount(receiver.id());

        // Fund sender with enough money for all limit tests
        transactionClient.deposit(senderAccount.id(), 200000.00);

        log.info("Test setup: sender {} (balance: 200000), receiver {}",
                senderAccount.accountNumber(), receiverAccount.accountNumber());
    }

    // ==================== DEFAULT LIMITS ====================

    @Test
    @DisplayName("Should create default limits when account is created")
    void createAccount_shouldHaveDefaultLimits() {
        // When
        AccountLimitsDto limits = accountClient.getLimits(senderAccount.id());

        // Then
        assertThat(limits).isNotNull();
        assertThat(limits.accountId()).isEqualTo(senderAccount.id());
        assertThat(limits.singleTxLimit()).isEqualByComparingTo(new BigDecimal("10000.00"));
        assertThat(limits.dailyLimit()).isEqualByComparingTo(new BigDecimal("50000.00"));
        assertThat(limits.currency()).isEqualTo("USD");

        log.info("Default limits: single={}, daily={}, currency={}",
                limits.singleTxLimit(), limits.dailyLimit(), limits.currency());
    }

    // ==================== SINGLE TRANSACTION LIMIT ====================

    @Test
    @DisplayName("Should allow transfer within single transaction limit")
    void transfer_withinSingleLimit_shouldSucceed() {
        // When - transfer exactly at single_tx_limit (10000)
        TransactionDto tx = transactionClient.transfer(
                senderAccount.id(), receiverAccount.id(), 10000.00);

        // Then
        assertThat(tx.status()).isEqualTo("COMPLETED");

        AccountDto receiverAfter = accountClient.getAccount(receiverAccount.id());
        assertThat(receiverAfter.balance()).isEqualByComparingTo(new BigDecimal("10000.00"));

        log.info("Transfer at single limit boundary succeeded: {}", tx.id());
    }

    @Test
    @DisplayName("Should reject transfer exceeding single transaction limit")
    void transfer_exceedingSingleLimit_shouldFail() {
        // When - transfer above single_tx_limit (10000)
        var response = transactionClient.transferRaw(
                senderAccount.id(), receiverAccount.id(), 10001.00);

        // Then
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("exceeds single transaction limit");

        // Verify balances unchanged
        AccountDto senderAfter = accountClient.getAccount(senderAccount.id());
        assertThat(senderAfter.balance()).isEqualByComparingTo(new BigDecimal("200000.00"));

        log.info("Transfer above single limit correctly rejected: {}", response.body());
    }

    @Test
    @DisplayName("Should reject withdrawal exceeding single transaction limit")
    void withdraw_exceedingSingleLimit_shouldFail() {
        // When - withdraw above single_tx_limit
        var response = transactionClient.withdrawRaw(
                senderAccount.id(), new BigDecimal("10001.00"));

        // Then
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("exceeds single transaction limit");

        log.info("Withdrawal above single limit correctly rejected");
    }

    // ==================== DAILY LIMIT ====================

    @Test
    @DisplayName("Should reject transfer when daily limit is exceeded")
    void transfer_exceedingDailyLimit_shouldFail() {
        // Given - make several transfers to approach daily limit (50000)
        // 5 transfers of 9000 = 45000
        for (int i = 0; i < 5; i++) {
            TransactionDto tx = transactionClient.transfer(
                    senderAccount.id(), receiverAccount.id(), 9000.00);
            assertThat(tx.status()).isEqualTo("COMPLETED");
            log.info("Transfer {} of 5 completed (9000 each)", i + 1);
        }

        // When - one more transfer of 9000 would make total 54000 > 50000
        var response = transactionClient.transferRaw(
                senderAccount.id(), receiverAccount.id(), 9000.00);

        // Then
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("Daily limit exceeded");

        log.info("6th transfer correctly rejected due to daily limit: {}", response.body());
    }

    @Test
    @DisplayName("Should reject withdrawal when daily limit is exceeded")
    void withdraw_exceedingDailyLimit_shouldFail() {
        // Given - spend 45000 of the daily limit via transfers
        for (int i = 0; i < 5; i++) {
            transactionClient.transfer(
                    senderAccount.id(), receiverAccount.id(), 9000.00);
        }

        // When - withdraw 9000 would make total 54000 > 50000
        var response = transactionClient.withdrawRaw(
                senderAccount.id(), new BigDecimal("9000.00"));

        // Then
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("Daily limit exceeded");

        log.info("Withdrawal correctly rejected due to daily limit");
    }

    @Test
    @DisplayName("Should allow transfer that fits exactly within remaining daily limit")
    void transfer_exactlyAtDailyLimit_shouldSucceed() {
        // Given - spend 45000 of the daily limit
        for (int i = 0; i < 5; i++) {
            transactionClient.transfer(
                    senderAccount.id(), receiverAccount.id(), 9000.00);
        }

        // When - transfer 5000 to reach exactly 50000
        TransactionDto tx = transactionClient.transfer(
                senderAccount.id(), receiverAccount.id(), 5000.00);

        // Then
        assertThat(tx.status()).isEqualTo("COMPLETED");
        log.info("Transfer reaching exact daily limit succeeded: {}", tx.id());
    }

    // ==================== DEPOSIT BYPASSES LIMITS ====================

    @Test
    @DisplayName("Should allow deposit regardless of limits")
    void deposit_shouldBypassLimits() {
        // When - deposit amount exceeding single_tx_limit
        TransactionDto tx = transactionClient.deposit(receiverAccount.id(), 99999.00);

        // Then
        assertThat(tx.status()).isEqualTo("COMPLETED");

        AccountDto receiverAfter = accountClient.getAccount(receiverAccount.id());
        assertThat(receiverAfter.balance()).isEqualByComparingTo(new BigDecimal("99999.00"));

        log.info("Large deposit bypassed limits as expected: {}", tx.id());
    }

    @Test
    @DisplayName("Should allow deposit even when daily limit is exhausted")
    void deposit_afterDailyLimitExhausted_shouldSucceed() {
        // Given - exhaust daily limit via transfers
        for (int i = 0; i < 5; i++) {
            transactionClient.transfer(
                    senderAccount.id(), receiverAccount.id(), 10000.00);
        }

        // When - deposit should still work
        TransactionDto tx = transactionClient.deposit(senderAccount.id(), 50000.00);

        // Then
        assertThat(tx.status()).isEqualTo("COMPLETED");
        log.info("Deposit after daily limit exhaustion succeeded: {}", tx.id());
    }

    // ==================== UPDATE LIMITS ====================

    @Test
    @DisplayName("Should update limits and enforce new values")
    void updateLimits_shouldEnforceNewValues() {
        // Given - raise single limit to 25000
        AccountLimitsDto updated = accountClient.updateLimits(
                senderAccount.id(),
                new BigDecimal("25000.00"),
                new BigDecimal("100000.00"));

        assertThat(updated.singleTxLimit()).isEqualByComparingTo(new BigDecimal("25000.00"));
        assertThat(updated.dailyLimit()).isEqualByComparingTo(new BigDecimal("100000.00"));

        // When - transfer 20000 (was above old limit 10000, within new limit 25000)
        TransactionDto tx = transactionClient.transfer(
                senderAccount.id(), receiverAccount.id(), 20000.00);

        // Then
        assertThat(tx.status()).isEqualTo("COMPLETED");
        log.info("Transfer with updated limits succeeded: {}", tx.id());
    }

    @Test
    @DisplayName("Should reject transfer after lowering single limit")
    void updateLimits_lowerSingleLimit_shouldReject() {
        // Given - lower single limit to 500
        accountClient.updateLimits(
                senderAccount.id(),
                new BigDecimal("500.00"),
                new BigDecimal("50000.00"));

        // When - try transfer of 1000 (above new limit 500)
        var response = transactionClient.transferRaw(
                senderAccount.id(), receiverAccount.id(), 1000.00);

        // Then
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("exceeds single transaction limit");

        log.info("Transfer correctly rejected after lowering limit");
    }

    @Test
    @DisplayName("Should read back updated limits via GET")
    void updateLimits_shouldBeReadable() {
        // Given
        BigDecimal newSingle = new BigDecimal("15000.00");
        BigDecimal newDaily = new BigDecimal("75000.00");

        // When
        accountClient.updateLimits(senderAccount.id(), newSingle, newDaily);
        AccountLimitsDto fetched = accountClient.getLimits(senderAccount.id());

        // Then
        assertThat(fetched.singleTxLimit()).isEqualByComparingTo(newSingle);
        assertThat(fetched.dailyLimit()).isEqualByComparingTo(newDaily);

        log.info("Limits updated and verified: single={}, daily={}",
                fetched.singleTxLimit(), fetched.dailyLimit());
    }

    // ==================== DAILY LIMIT COUNTS BOTH TRANSFERS AND WITHDRAWALS ====================

    @Test
    @DisplayName("Should count both transfers and withdrawals toward daily limit")
    void dailyLimit_shouldCountTransfersAndWithdrawals() {
        // Given - make transfers totaling 40000
        for (int i = 0; i < 4; i++) {
            transactionClient.transfer(
                    senderAccount.id(), receiverAccount.id(), 10000.00);
        }

        // And - make withdrawal of 8000 (total: 48000)
        transactionClient.withdraw(senderAccount.id(), 8000.00);

        // When - try another transfer of 5000 (would make 53000 > 50000)
        var response = transactionClient.transferRaw(
                senderAccount.id(), receiverAccount.id(), 5000.00);

        // Then
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("Daily limit exceeded");

        log.info("Mixed transfer+withdrawal daily limit enforcement works correctly");
    }
}
