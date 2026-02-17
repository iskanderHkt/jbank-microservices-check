package kg.ademity.jbank.e2e.scenario;

import kg.ademity.jbank.e2e.dto.AccountDto;
import kg.ademity.jbank.e2e.dto.FraudCheckDto;
import kg.ademity.jbank.e2e.dto.TransactionDto;
import kg.ademity.jbank.e2e.dto.UserDto;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Full Journey E2E Test - Complete User Story")
class FullJourneyTest extends BaseTest {

    @Test
    @DisplayName("Complete banking journey: register -> create accounts -> deposit -> transfer -> verify")
    void completeBankingJourney() {
        log.info("=== STARTING FULL BANKING JOURNEY TEST ===");

        // ========== STEP 1: User Registration ==========
        log.info("STEP 1: Creating users...");

        UserDto alice = userClient.createUser(uniqueUsername("alice"));
        UserDto bob = userClient.createUser(uniqueUsername("bob"));
        UserDto charlie = userClient.createUser(uniqueUsername("charlie"));

        assertThat(alice.id()).isNotNull();
        assertThat(bob.id()).isNotNull();
        assertThat(charlie.id()).isNotNull();

        log.info("  Created Alice: {}", alice.id());
        log.info("  Created Bob: {}", bob.id());
        log.info("  Created Charlie: {}", charlie.id());

        // ========== STEP 2: Account Creation ==========
        log.info("STEP 2: Creating accounts...");

        AccountDto aliceChecking = accountClient.createCheckingAccount(alice.id());
        AccountDto aliceSavings = accountClient.createSavingsAccount(alice.id());
        AccountDto bobChecking = accountClient.createCheckingAccount(bob.id());
        AccountDto charlieChecking = accountClient.createCheckingAccount(charlie.id());

        log.info("  Alice checking: {} ({})", aliceChecking.accountNumber(), aliceChecking.id());
        log.info("  Alice savings: {} ({})", aliceSavings.accountNumber(), aliceSavings.id());
        log.info("  Bob checking: {} ({})", bobChecking.accountNumber(), bobChecking.id());
        log.info("  Charlie checking: {} ({})", charlieChecking.accountNumber(), charlieChecking.id());

        // Verify Alice has 2 accounts
        List<AccountDto> aliceAccounts = accountClient.getUserAccounts(alice.id());
        assertThat(aliceAccounts).hasSize(2);

        // ========== STEP 3: Initial Deposits ==========
        log.info("STEP 3: Initial deposits...");

        TransactionDto aliceDeposit = transactionClient.deposit(aliceChecking.id(), 5000.00);
        TransactionDto bobDeposit = transactionClient.deposit(bobChecking.id(), 3000.00);
        TransactionDto charlieDeposit = transactionClient.deposit(charlieChecking.id(), 1000.00);

        assertThat(aliceDeposit.status()).isEqualTo("COMPLETED");
        assertThat(bobDeposit.status()).isEqualTo("COMPLETED");
        assertThat(charlieDeposit.status()).isEqualTo("COMPLETED");

        log.info("  Alice deposited 5000 (tx: {})", aliceDeposit.id());
        log.info("  Bob deposited 3000 (tx: {})", bobDeposit.id());
        log.info("  Charlie deposited 1000 (tx: {})", charlieDeposit.id());

        // ========== STEP 4: Internal Transfer (Alice checking -> savings) ==========
        log.info("STEP 4: Alice moves money to savings...");

        TransactionDto aliceInternal = transactionClient.transfer(
                aliceChecking.id(),
                aliceSavings.id(),
                2000.00
        );

        assertThat(aliceInternal.status()).isEqualTo("COMPLETED");

        AccountDto aliceCheckingAfter = accountClient.getAccount(aliceChecking.id());
        AccountDto aliceSavingsAfter = accountClient.getAccount(aliceSavings.id());

        assertThat(aliceCheckingAfter.balance()).isEqualByComparingTo(new BigDecimal("3000.00"));
        assertThat(aliceSavingsAfter.balance()).isEqualByComparingTo(new BigDecimal("2000.00"));

        log.info("  Alice transferred 2000 to savings");
        log.info("  Alice checking: {}, savings: {}",
                aliceCheckingAfter.balance(), aliceSavingsAfter.balance());

        // ========== STEP 5: Inter-user Transfers ==========
        log.info("STEP 5: Inter-user transfers...");

        // Alice pays Bob 500
        TransactionDto aliceToBob = transactionClient.transfer(
                aliceChecking.id(),
                bobChecking.id(),
                500.00
        );

        // Bob pays Charlie 200
        TransactionDto bobToCharlie = transactionClient.transfer(
                bobChecking.id(),
                charlieChecking.id(),
                200.00
        );

        // Charlie pays Alice back 100
        TransactionDto charlieToAlice = transactionClient.transfer(
                charlieChecking.id(),
                aliceChecking.id(),
                100.00
        );

        assertThat(aliceToBob.status()).isEqualTo("COMPLETED");
        assertThat(bobToCharlie.status()).isEqualTo("COMPLETED");
        assertThat(charlieToAlice.status()).isEqualTo("COMPLETED");

        log.info("  Alice -> Bob: 500 (tx: {})", aliceToBob.id());
        log.info("  Bob -> Charlie: 200 (tx: {})", bobToCharlie.id());
        log.info("  Charlie -> Alice: 100 (tx: {})", charlieToAlice.id());

        // ========== STEP 6: Verify Fraud Checks Were Logged ==========
        log.info("STEP 6: Verifying fraud checks in MongoDB...");

        FraudCheckDto aliceToBobFraud = fraudClient.getByTransactionId(aliceToBob.id());
        FraudCheckDto bobToCharlieFraud = fraudClient.getByTransactionId(bobToCharlie.id());
        FraudCheckDto charlieToAliceFraud = fraudClient.getByTransactionId(charlieToAlice.id());

        assertThat(aliceToBobFraud).isNotNull();
        assertThat(bobToCharlieFraud).isNotNull();
        assertThat(charlieToAliceFraud).isNotNull();

        // All should be APPROVED (small amounts)
        assertThat(aliceToBobFraud.decision()).isEqualTo("APPROVED");
        assertThat(bobToCharlieFraud.decision()).isEqualTo("APPROVED");
        assertThat(charlieToAliceFraud.decision()).isEqualTo("APPROVED");

        log.info("  All fraud checks logged and APPROVED");
        log.info("  Alice->Bob fraud score: {}", aliceToBobFraud.totalScore());
        log.info("  Bob->Charlie fraud score: {}", bobToCharlieFraud.totalScore());
        log.info("  Charlie->Alice fraud score: {}", charlieToAliceFraud.totalScore());

        // ========== STEP 7: Final Balance Verification ==========
        log.info("STEP 7: Final balance verification...");

        AccountDto aliceCheckingFinal = accountClient.getAccount(aliceChecking.id());
        AccountDto aliceSavingsFinal = accountClient.getAccount(aliceSavings.id());
        AccountDto bobCheckingFinal = accountClient.getAccount(bobChecking.id());
        AccountDto charlieCheckingFinal = accountClient.getAccount(charlieChecking.id());

        // Alice checking: 5000 - 2000 (to savings) - 500 (to Bob) + 100 (from Charlie) = 2600
        assertThat(aliceCheckingFinal.balance()).isEqualByComparingTo(new BigDecimal("2600.00"));

        // Alice savings: 0 + 2000 = 2000
        assertThat(aliceSavingsFinal.balance()).isEqualByComparingTo(new BigDecimal("2000.00"));

        // Bob: 3000 + 500 (from Alice) - 200 (to Charlie) = 3300
        assertThat(bobCheckingFinal.balance()).isEqualByComparingTo(new BigDecimal("3300.00"));

        // Charlie: 1000 + 200 (from Bob) - 100 (to Alice) = 1100
        assertThat(charlieCheckingFinal.balance()).isEqualByComparingTo(new BigDecimal("1100.00"));

        log.info("  Alice checking: {} (expected: 2600)", aliceCheckingFinal.balance());
        log.info("  Alice savings: {} (expected: 2000)", aliceSavingsFinal.balance());
        log.info("  Bob checking: {} (expected: 3300)", bobCheckingFinal.balance());
        log.info("  Charlie checking: {} (expected: 1100)", charlieCheckingFinal.balance());

        // ========== STEP 8: Verify Total Money Conservation ==========
        log.info("STEP 8: Verifying money conservation...");

        BigDecimal totalMoney = aliceCheckingFinal.balance()
                .add(aliceSavingsFinal.balance())
                .add(bobCheckingFinal.balance())
                .add(charlieCheckingFinal.balance());

        // Total deposited: 5000 + 3000 + 1000 = 9000
        assertThat(totalMoney).isEqualByComparingTo(new BigDecimal("9000.00"));

        log.info("  Total money in system: {} (expected: 9000)", totalMoney);
        log.info("  Money conservation: VERIFIED");

        log.info("=== FULL BANKING JOURNEY TEST COMPLETED SUCCESSFULLY ===");
    }

    @Test
    @DisplayName("High-value transfer journey with fraud detection")
    void highValueTransferJourney() {
        log.info("=== STARTING HIGH-VALUE TRANSFER JOURNEY ===");

        // Setup
        UserDto wealthy = userClient.createUser(uniqueUsername("wealthy"));
        UserDto merchant = userClient.createUser(uniqueUsername("merchant"));

        AccountDto wealthyAccount = accountClient.createCheckingAccount(wealthy.id());
        AccountDto merchantAccount = accountClient.createCheckingAccount(merchant.id());

        // Raise limits so high-value transfers aren't blocked by limit checks
        accountClient.updateLimits(wealthyAccount.id(),
                new BigDecimal("100000.00"), new BigDecimal("500000.00"));

        // Large initial deposit
        transactionClient.deposit(wealthyAccount.id(), 100000.00);

        // Transfer that triggers LARGE_AMOUNT rule (10000-50000)
        log.info("Attempting large transfer (25000)...");

        TransactionDto largeTransfer = transactionClient.transfer(
                wealthyAccount.id(),
                merchantAccount.id(),
                25000.00
        );

        assertThat(largeTransfer.status()).isEqualTo("COMPLETED");

        // Verify fraud check
        FraudCheckDto fraudCheck = fraudClient.getByTransactionId(largeTransfer.id());

        assertThat(fraudCheck.triggeredRules())
                .extracting(FraudCheckDto.RuleResultDto::ruleType)
                .contains("LARGE_AMOUNT");

        log.info("Large transfer completed with fraud check:");
        log.info("  Transaction ID: {}", largeTransfer.id());
        log.info("  Decision: {}", fraudCheck.decision());
        log.info("  Score: {}", fraudCheck.totalScore());
        log.info("  Triggered rules:");
        fraudCheck.triggeredRules().forEach(rule ->
                log.info("    - {} ({} points): {}", rule.ruleType(), rule.score(), rule.description()));

        // Try critical amount (should be blocked)
        log.info("Attempting critical transfer (50000)...");

        var criticalResponse = transactionClient.transferRaw(
                wealthyAccount.id(),
                merchantAccount.id(),
                50000.00
        );

        assertThat(criticalResponse.statusCode()).isEqualTo(403);
        log.info("Critical transfer blocked as expected: {}", criticalResponse.statusCode());

        // Verify wealthy account wasn't debited
        AccountDto wealthyFinal = accountClient.getAccount(wealthyAccount.id());
        assertThat(wealthyFinal.balance()).isEqualByComparingTo(new BigDecimal("75000.00")); // 100000 - 25000

        log.info("=== HIGH-VALUE TRANSFER JOURNEY COMPLETED ===");
    }
}
