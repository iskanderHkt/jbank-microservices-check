package kg.ademity.jbank.e2e.scenario;

import kg.ademity.jbank.e2e.dto.AccountDto;
import kg.ademity.jbank.e2e.dto.TransactionDto;
import kg.ademity.jbank.e2e.dto.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Event-Driven Flow E2E Tests - Async Transfer + Kafka Outbox")
class EventDrivenFlowTest extends BaseTest {

    private UserDto sender;
    private UserDto receiver;
    private AccountDto senderAccount;
    private AccountDto receiverAccount;

    @BeforeEach
    void setUp() {
        sender = userClient.createUser(uniqueUsername("event_sender"));
        receiver = userClient.createUser(uniqueUsername("event_receiver"));

        senderAccount = accountClient.createCheckingAccount(sender.id());
        receiverAccount = accountClient.createCheckingAccount(receiver.id());

        transactionClient.deposit(senderAccount.id(), 50000.00);

        log.info("Event-driven test setup: sender {} (balance: 50000), receiver {}",
                senderAccount.accountNumber(), receiverAccount.accountNumber());
    }

    @Test
    @DisplayName("Transfer should return 202 PENDING and eventually complete")
    void transfer_shouldReturnPendingThenComplete() {
        // When - initiate async transfer
        TransactionDto pending = transactionClient.transferAsync(
                senderAccount.id(), receiverAccount.id(), 500.00);

        // Then - should be PENDING initially
        assertThat(pending).isNotNull();
        assertThat(pending.id()).isNotNull();
        assertThat(pending.status()).isEqualTo("PENDING");
        assertThat(pending.type()).isEqualTo("TRANSFER");

        log.info("Transfer initiated with PENDING status: {}", pending.id());

        // Poll until completed
        TransactionDto completed = transactionClient.waitForCompletion(pending.id(), 10000);

        assertThat(completed.status()).isEqualTo("COMPLETED");
        assertThat(completed.completedAt()).isNotNull();
        assertThat(completed.amount()).isEqualByComparingTo(new BigDecimal("500.00"));

        log.info("Transfer completed: {}", completed.id());

        // Verify balances
        AccountDto senderAfter = accountClient.getAccount(senderAccount.id());
        AccountDto receiverAfter = accountClient.getAccount(receiverAccount.id());

        assertThat(senderAfter.balance()).isEqualByComparingTo(new BigDecimal("49500.00"));
        assertThat(receiverAfter.balance()).isEqualByComparingTo(new BigDecimal("500.00"));

        log.info("Balances verified: sender={}, receiver={}",
                senderAfter.balance(), receiverAfter.balance());
    }

    @Test
    @DisplayName("Multiple async transfers should all complete correctly")
    void multipleAsyncTransfers_shouldComplete() {
        // When - initiate multiple async transfers
        TransactionDto tx1 = transactionClient.transferAsync(
                senderAccount.id(), receiverAccount.id(), 100.00);
        TransactionDto tx2 = transactionClient.transferAsync(
                senderAccount.id(), receiverAccount.id(), 200.00);
        TransactionDto tx3 = transactionClient.transferAsync(
                senderAccount.id(), receiverAccount.id(), 300.00);

        // Then - all should be PENDING initially
        assertThat(tx1.status()).isEqualTo("PENDING");
        assertThat(tx2.status()).isEqualTo("PENDING");
        assertThat(tx3.status()).isEqualTo("PENDING");

        // Wait for all to complete
        TransactionDto completed1 = transactionClient.waitForCompletion(tx1.id(), 10000);
        TransactionDto completed2 = transactionClient.waitForCompletion(tx2.id(), 10000);
        TransactionDto completed3 = transactionClient.waitForCompletion(tx3.id(), 10000);

        assertThat(completed1.status()).isEqualTo("COMPLETED");
        assertThat(completed2.status()).isEqualTo("COMPLETED");
        assertThat(completed3.status()).isEqualTo("COMPLETED");

        // Verify final balances: 50000 - 100 - 200 - 300 = 49400
        AccountDto senderAfter = accountClient.getAccount(senderAccount.id());
        AccountDto receiverAfter = accountClient.getAccount(receiverAccount.id());

        assertThat(senderAfter.balance()).isEqualByComparingTo(new BigDecimal("49400.00"));
        assertThat(receiverAfter.balance()).isEqualByComparingTo(new BigDecimal("600.00"));

        log.info("All 3 async transfers completed. Sender: {}, Receiver: {}",
                senderAfter.balance(), receiverAfter.balance());
    }

    @Test
    @DisplayName("Transfer with existing polling helper should work end-to-end")
    void transfer_withPollingHelper_shouldComplete() {
        // When - use the full transfer() method (202 + auto-poll)
        TransactionDto tx = transactionClient.transfer(
                senderAccount.id(), receiverAccount.id(), 1000.00);

        // Then - should be COMPLETED (polling is internal)
        assertThat(tx.status()).isEqualTo("COMPLETED");
        assertThat(tx.amount()).isEqualByComparingTo(new BigDecimal("1000.00"));

        log.info("Transfer with auto-polling completed: {}", tx.id());
    }
}
