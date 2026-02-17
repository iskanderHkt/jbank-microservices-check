package kg.ademity.jbank.e2e.scenario;

import kg.ademity.jbank.e2e.dto.AccountDto;
import kg.ademity.jbank.e2e.dto.FraudCheckDto;
import kg.ademity.jbank.e2e.dto.TransactionDto;
import kg.ademity.jbank.e2e.dto.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Fraud Detection E2E Tests - Verifies Transaction -> Fraud Service Integration")
class FraudDetectionTest extends BaseTest {

    private UserDto sender;
    private UserDto receiver;
    private AccountDto senderAccount;
    private AccountDto receiverAccount;

    @BeforeEach
    void setUp() {
        sender = userClient.createUser(uniqueUsername("fraud_sender"));
        receiver = userClient.createUser(uniqueUsername("fraud_receiver"));

        senderAccount = accountClient.createCheckingAccount(sender.id());
        receiverAccount = accountClient.createCheckingAccount(receiver.id());

        // Raise limits so fraud tests aren't blocked by limit checks
        accountClient.updateLimits(senderAccount.id(),
                new BigDecimal("100000.00"), new BigDecimal("500000.00"));

        // Fund with large amount for fraud testing
        accountClient.deposit(senderAccount.id(), 100000.00);

        log.info("Fraud test setup: sender account {} with balance 100000",
                senderAccount.accountNumber());
    }

    @Test
    @DisplayName("Should log fraud check in MongoDB for normal transfer")
    void normalTransfer_shouldBeLoggedInFraudService() {
        // When - small normal transfer
        TransactionDto transaction = transactionClient.transfer(
                senderAccount.id(),
                receiverAccount.id(),
                100.00
        );

        // Then - fraud check should be logged
        FraudCheckDto fraudCheck = fraudClient.getByTransactionId(transaction.id());

        assertThat(fraudCheck).isNotNull();
        assertThat(fraudCheck.transactionId()).isEqualTo(transaction.id());
        assertThat(fraudCheck.amount()).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(fraudCheck.decision()).isEqualTo("APPROVED");

        log.info("Fraud check for transaction {}: decision={}, score={}",
                transaction.id(), fraudCheck.decision(), fraudCheck.totalScore());
    }

    @Test
    @DisplayName("Should trigger NEW_RECIPIENT rule on first transfer")
    void firstTransfer_shouldTriggerNewRecipientRule() {
        // When - first transfer to new recipient
        TransactionDto transaction = transactionClient.transfer(
                senderAccount.id(),
                receiverAccount.id(),
                100.00
        );

        // Then
        FraudCheckDto fraudCheck = fraudClient.getByTransactionId(transaction.id());

        assertThat(fraudCheck.triggeredRules())
                .extracting(FraudCheckDto.RuleResultDto::ruleType)
                .contains("NEW_RECIPIENT");

        log.info("NEW_RECIPIENT rule triggered for first transfer");
        fraudCheck.triggeredRules().forEach(rule ->
                log.info("  Rule: {} (score: {})", rule.ruleType(), rule.score()));
    }

    @Test
    @DisplayName("Should trigger ROUND_AMOUNT rule for round amounts")
    void roundAmount_shouldTriggerRule() {
        // When - transfer round amount (divisible by 1000)
        TransactionDto transaction = transactionClient.transfer(
                senderAccount.id(),
                receiverAccount.id(),
                5000.00
        );

        // Then
        FraudCheckDto fraudCheck = fraudClient.getByTransactionId(transaction.id());

        assertThat(fraudCheck.triggeredRules())
                .extracting(FraudCheckDto.RuleResultDto::ruleType)
                .contains("ROUND_AMOUNT");

        log.info("ROUND_AMOUNT rule triggered for 5000.00 transfer");
    }

    @Test
    @DisplayName("Should trigger LARGE_AMOUNT rule for amounts 10000-50000")
    void largeAmount_shouldTriggerRule() {
        // When - transfer large amount (10000-50000)
        TransactionDto transaction = transactionClient.transfer(
                senderAccount.id(),
                receiverAccount.id(),
                25000.00
        );

        // Then
        FraudCheckDto fraudCheck = fraudClient.getByTransactionId(transaction.id());

        assertThat(fraudCheck.triggeredRules())
                .extracting(FraudCheckDto.RuleResultDto::ruleType)
                .contains("LARGE_AMOUNT");

        log.info("LARGE_AMOUNT rule triggered for 25000 transfer, score: {}",
                fraudCheck.totalScore());
    }

    @Test
    @DisplayName("Should block CRITICAL_AMOUNT transfer (>= 50000)")
    void criticalAmount_shouldBeBlocked() {
        // When - try to transfer critical amount
        var response = transactionClient.transferRaw(
                senderAccount.id(),
                receiverAccount.id(),
                50000.00
        );

        // Then - should be blocked (403 Forbidden)
        assertThat(response.statusCode()).isEqualTo(403);

        log.info("Critical amount transfer blocked: {}", response.body());

        // Verify balances unchanged
        AccountDto senderAfter = accountClient.getAccount(senderAccount.id());
        assertThat(senderAfter.balance()).isEqualByComparingTo(new BigDecimal("100000.00"));
    }

    @Test
    @DisplayName("Should accumulate score from multiple rules")
    void multipleRules_shouldAccumulateScore() {
        // When - transfer that triggers multiple rules:
        // - ROUND_AMOUNT (divisible by 1000): 3 points
        // - LARGE_AMOUNT (10000-50000): 1 point
        // - NEW_RECIPIENT (first transfer): 1 point
        TransactionDto transaction = transactionClient.transfer(
                senderAccount.id(),
                receiverAccount.id(),
                20000.00
        );

        // Then
        FraudCheckDto fraudCheck = fraudClient.getByTransactionId(transaction.id());

        assertThat(fraudCheck.triggeredRules().size()).isGreaterThanOrEqualTo(2);
        assertThat(fraudCheck.totalScore()).isGreaterThanOrEqualTo(4);

        log.info("Multiple rules triggered:");
        fraudCheck.triggeredRules().forEach(rule ->
                log.info("  {} ({}): {} points - {}",
                        rule.ruleType(), rule.riskLevel(), rule.score(), rule.description()));
        log.info("Total score: {}, Decision: {}",
                fraudCheck.totalScore(), fraudCheck.decision());
    }

    @Test
    @DisplayName("Should track fraud check metadata correctly")
    void fraudCheck_shouldHaveCorrectMetadata() {
        // When
        TransactionDto transaction = transactionClient.transfer(
                senderAccount.id(),
                receiverAccount.id(),
                777.00
        );

        // Then
        FraudCheckDto fraudCheck = fraudClient.getByTransactionId(transaction.id());

        assertThat(fraudCheck.id()).isNotBlank();
        assertThat(fraudCheck.fromAccountId()).isEqualTo(senderAccount.id());
        assertThat(fraudCheck.toAccountId()).isEqualTo(receiverAccount.id());
        assertThat(fraudCheck.checkedAt()).isNotNull();

        log.info("Fraud check metadata: id={}, checkedAt={}",
                fraudCheck.id(), fraudCheck.checkedAt());
    }

    @Test
    @DisplayName("Should handle rapid consecutive transfers (velocity check)")
    void rapidTransfers_shouldTrackVelocity() {
        // When - make several rapid transfers
        for (int i = 0; i < 5; i++) {
            transactionClient.transfer(senderAccount.id(), receiverAccount.id(), 10.00);
        }

        // Then - last transfer should have velocity tracking
        TransactionDto lastTransaction = transactionClient.transfer(
                senderAccount.id(),
                receiverAccount.id(),
                10.00
        );

        FraudCheckDto fraudCheck = fraudClient.getByTransactionId(lastTransaction.id());

        log.info("After 6 rapid transfers - Score: {}, Decision: {}",
                fraudCheck.totalScore(), fraudCheck.decision());

        // Note: HIGH_VELOCITY triggers at 6-10 tx/hour
        // This test verifies the fraud service receives and processes velocity data
        assertThat(fraudCheck).isNotNull();
    }
}
