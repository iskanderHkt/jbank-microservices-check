package kg.ademity.jbank.e2e.scenario;

import kg.ademity.jbank.e2e.dto.AccountDto;
import kg.ademity.jbank.e2e.dto.TransactionDto;
import kg.ademity.jbank.e2e.dto.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Transfer Flow E2E Tests - Full Path: User -> Account -> Transaction -> Fraud")
class TransferFlowTest extends BaseTest {

    private UserDto sender;
    private UserDto receiver;
    private AccountDto senderAccount;
    private AccountDto receiverAccount;

    @BeforeEach
    void setUp() {
        // Create two users
        sender = userClient.createUser(uniqueUsername("sender"));
        receiver = userClient.createUser(uniqueUsername("receiver"));

        // Create accounts for each
        senderAccount = accountClient.createCheckingAccount(sender.id());
        receiverAccount = accountClient.createCheckingAccount(receiver.id());

        // Fund sender's account
        accountClient.deposit(senderAccount.id(), 10000.00);

        log.info("Test setup complete:");
        log.info("  Sender: {} -> Account: {} (balance: 10000)",
                sender.username(), senderAccount.accountNumber());
        log.info("  Receiver: {} -> Account: {} (balance: 0)",
                receiver.username(), receiverAccount.accountNumber());
    }

    @Test
    @DisplayName("Should transfer money between two users successfully")
    void transfer_shouldMoveMoney() {
        // When
        TransactionDto transaction = transactionClient.transfer(
                senderAccount.id(),
                receiverAccount.id(),
                500.00
        );

        // Then
        assertThat(transaction).isNotNull();
        assertThat(transaction.id()).isNotNull();
        assertThat(transaction.type()).isEqualTo("TRANSFER");
        assertThat(transaction.status()).isEqualTo("COMPLETED");
        assertThat(transaction.amount()).isEqualByComparingTo(new BigDecimal("500.00"));
        assertThat(transaction.fromAccountId()).isEqualTo(senderAccount.id());
        assertThat(transaction.toAccountId()).isEqualTo(receiverAccount.id());

        // Verify balances changed
        AccountDto updatedSender = accountClient.getAccount(senderAccount.id());
        AccountDto updatedReceiver = accountClient.getAccount(receiverAccount.id());

        assertThat(updatedSender.balance()).isEqualByComparingTo(new BigDecimal("9500.00"));
        assertThat(updatedReceiver.balance()).isEqualByComparingTo(new BigDecimal("500.00"));

        log.info("Transfer successful: {} from {} to {}",
                transaction.amount(), senderAccount.accountNumber(), receiverAccount.accountNumber());
        log.info("Sender balance: {}, Receiver balance: {}",
                updatedSender.balance(), updatedReceiver.balance());
    }

    @Test
    @DisplayName("Should create transaction record that can be fetched")
    void transfer_shouldCreateFetchableTransaction() {
        // Given
        TransactionDto created = transactionClient.transfer(
                senderAccount.id(),
                receiverAccount.id(),
                250.00
        );

        // When
        TransactionDto fetched = transactionClient.getTransaction(created.id());

        // Then
        assertThat(fetched.id()).isEqualTo(created.id());
        assertThat(fetched.amount()).isEqualByComparingTo(new BigDecimal("250.00"));
        assertThat(fetched.status()).isEqualTo("COMPLETED");

        log.info("Transaction {} is fetchable", fetched.id());
    }

    @Test
    @DisplayName("Should fail transfer with insufficient funds")
    void transfer_insufficientFunds_shouldFail() {
        // When - try to transfer more than available
        var response = transactionClient.transferRaw(
                senderAccount.id(),
                receiverAccount.id(),
                99999.00
        );

        // Then
        assertThat(response.statusCode()).isEqualTo(400);

        // Verify balances unchanged
        AccountDto senderAfter = accountClient.getAccount(senderAccount.id());
        AccountDto receiverAfter = accountClient.getAccount(receiverAccount.id());

        assertThat(senderAfter.balance()).isEqualByComparingTo(new BigDecimal("10000.00"));
        assertThat(receiverAfter.balance()).isEqualByComparingTo(BigDecimal.ZERO);

        log.info("Transfer correctly rejected due to insufficient funds");
    }

    @Test
    @DisplayName("Should fail transfer to same account")
    void transfer_sameAccount_shouldFail() {
        // When
        var response = transactionClient.transferRaw(
                senderAccount.id(),
                senderAccount.id(),
                100.00
        );

        // Then
        assertThat(response.statusCode()).isEqualTo(400);
        log.info("Transfer to same account correctly rejected: {}", response.body());
    }

    @Test
    @DisplayName("Should handle multiple sequential transfers")
    void multipleTransfers_shouldMaintainConsistency() {
        // When
        transactionClient.transfer(senderAccount.id(), receiverAccount.id(), 100.00);
        transactionClient.transfer(senderAccount.id(), receiverAccount.id(), 200.00);
        transactionClient.transfer(senderAccount.id(), receiverAccount.id(), 300.00);

        // Then
        AccountDto senderFinal = accountClient.getAccount(senderAccount.id());
        AccountDto receiverFinal = accountClient.getAccount(receiverAccount.id());

        // 10000 - 100 - 200 - 300 = 9400
        assertThat(senderFinal.balance()).isEqualByComparingTo(new BigDecimal("9400.00"));
        // 0 + 100 + 200 + 300 = 600
        assertThat(receiverFinal.balance()).isEqualByComparingTo(new BigDecimal("600.00"));

        log.info("Multiple transfers completed. Sender: {}, Receiver: {}",
                senderFinal.balance(), receiverFinal.balance());
    }

    @Test
    @DisplayName("Should handle bidirectional transfers")
    void bidirectionalTransfers_shouldWork() {
        // Fund receiver too
        accountClient.deposit(receiverAccount.id(), 5000.00);

        // When - transfer in both directions
        transactionClient.transfer(senderAccount.id(), receiverAccount.id(), 1000.00);
        transactionClient.transfer(receiverAccount.id(), senderAccount.id(), 500.00);

        // Then
        AccountDto senderFinal = accountClient.getAccount(senderAccount.id());
        AccountDto receiverFinal = accountClient.getAccount(receiverAccount.id());

        // Sender: 10000 - 1000 + 500 = 9500
        assertThat(senderFinal.balance()).isEqualByComparingTo(new BigDecimal("9500.00"));
        // Receiver: 5000 + 1000 - 500 = 5500
        assertThat(receiverFinal.balance()).isEqualByComparingTo(new BigDecimal("5500.00"));

        log.info("Bidirectional transfers completed");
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

        assertThat(senderAfter.balance()).isEqualByComparingTo(new BigDecimal("9500.00"));
        assertThat(receiverAfter.balance()).isEqualByComparingTo(new BigDecimal("500.00"));

        log.info("Balances verified: sender={}, receiver={}",
                senderAfter.balance(), receiverAfter.balance());
    }
}
