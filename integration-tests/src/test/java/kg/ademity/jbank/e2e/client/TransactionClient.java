package kg.ademity.jbank.e2e.client;

import kg.ademity.jbank.e2e.config.TestConfig;
import kg.ademity.jbank.e2e.dto.TransactionDepositRequest;
import kg.ademity.jbank.e2e.dto.TransactionDto;
import kg.ademity.jbank.e2e.dto.TransactionWithdrawRequest;
import kg.ademity.jbank.e2e.dto.TransferRequest;

import java.math.BigDecimal;
import java.net.http.HttpResponse;
import java.util.UUID;

public class TransactionClient extends BaseClient {

    public TransactionClient() {
        super(TestConfig.TRANSACTION_SERVICE_URL, "/api/transactions");
    }

    public TransactionDto transfer(UUID fromAccountId, UUID toAccountId, BigDecimal amount, String description) {
        return post("/transfer",
                new TransferRequest(fromAccountId, toAccountId, amount, description),
                TransactionDto.class);
    }

    public TransactionDto transfer(UUID fromAccountId, UUID toAccountId, double amount) {
        return transfer(fromAccountId, toAccountId, BigDecimal.valueOf(amount), "E2E Test Transfer");
    }

    public HttpResponse<String> transferRaw(UUID fromAccountId, UUID toAccountId, BigDecimal amount, String description) {
        return postRaw("/transfer", new TransferRequest(fromAccountId, toAccountId, amount, description));
    }

    public HttpResponse<String> transferRaw(UUID fromAccountId, UUID toAccountId, double amount) {
        return transferRaw(fromAccountId, toAccountId, BigDecimal.valueOf(amount), "E2E Test Transfer");
    }

    public TransactionDto deposit(UUID toAccountId, BigDecimal amount, String description) {
        return post("/deposit",
                new TransactionDepositRequest(toAccountId, amount, description),
                TransactionDto.class);
    }

    public TransactionDto deposit(UUID toAccountId, double amount) {
        return deposit(toAccountId, BigDecimal.valueOf(amount), "E2E Test Deposit");
    }

    public TransactionDto withdraw(UUID fromAccountId, BigDecimal amount, String description) {
        return post("/withdraw",
                new TransactionWithdrawRequest(fromAccountId, amount, description),
                TransactionDto.class);
    }

    public TransactionDto withdraw(UUID fromAccountId, double amount) {
        return withdraw(fromAccountId, BigDecimal.valueOf(amount), "E2E Test Withdrawal");
    }

    public HttpResponse<String> withdrawRaw(UUID fromAccountId, BigDecimal amount) {
        return postRaw("/withdraw",
                new TransactionWithdrawRequest(fromAccountId, amount, "E2E Test Withdrawal"));
    }

    public TransactionDto getTransaction(UUID transactionId) {
        return get("/" + transactionId, TransactionDto.class);
    }
}
