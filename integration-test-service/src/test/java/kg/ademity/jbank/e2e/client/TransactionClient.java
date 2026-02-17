package kg.ademity.jbank.e2e.client;

import kg.ademity.jbank.e2e.config.TestConfig;
import kg.ademity.jbank.e2e.dto.TransactionDepositRequest;
import kg.ademity.jbank.e2e.dto.TransactionDto;
import kg.ademity.jbank.e2e.dto.TransactionWithdrawRequest;
import kg.ademity.jbank.e2e.dto.TransferRequest;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.util.UUID;

public class TransactionClient extends BaseClient {

    private static final long POLL_INTERVAL_MS = 200;
    private static final long DEFAULT_TIMEOUT_MS = 10000;

    public TransactionClient() {
        super(TestConfig.TRANSACTION_SERVICE_URL, "/api/transactions");
    }

    /**
     * Initiate async transfer (returns 202 PENDING), then poll until completed.
     */
    public TransactionDto transfer(UUID fromAccountId, UUID toAccountId, BigDecimal amount, String description) {
        TransactionDto pending = post("/transfer",
                new TransferRequest(fromAccountId, toAccountId, amount, description),
                TransactionDto.class, 202);

        return waitForCompletion(pending.id(), DEFAULT_TIMEOUT_MS);
    }

    public TransactionDto transfer(UUID fromAccountId, UUID toAccountId, double amount) {
        return transfer(fromAccountId, toAccountId, BigDecimal.valueOf(amount), "E2E Test Transfer");
    }

    /**
     * Initiate async transfer, return the raw HTTP response (for error testing).
     * Note: validation errors (400) are returned synchronously.
     * For fraud-blocked transfers (403), the async processor blocks them,
     * so we need to poll and check the status.
     */
    public HttpResponse<String> transferRaw(UUID fromAccountId, UUID toAccountId, BigDecimal amount, String description) {
        HttpResponse<String> response = postRaw("/transfer", new TransferRequest(fromAccountId, toAccountId, amount, description));

        // If the response is not 202, return it directly (validation error)
        if (response.statusCode() != 202) {
            return response;
        }

        // For 202, poll until terminal state and return the final status
        try {
            TransactionDto pending = objectMapper.readValue(response.body(), TransactionDto.class);
            TransactionDto completed = waitForTerminalState(pending.id(), DEFAULT_TIMEOUT_MS);

            if ("BLOCKED".equals(completed.status())) {
                // Simulate 403 for backwards compatibility with existing tests
                String body = objectMapper.writeValueAsString(completed);
                return new SimpleHttpResponse(403, body);
            } else if ("FAILED".equals(completed.status())) {
                String body = objectMapper.writeValueAsString(completed);
                return new SimpleHttpResponse(400, body);
            }

            // COMPLETED
            String body = objectMapper.writeValueAsString(completed);
            return new SimpleHttpResponse(202, body);
        } catch (Exception e) {
            throw new RuntimeException("Failed to process async transfer response", e);
        }
    }

    public HttpResponse<String> transferRaw(UUID fromAccountId, UUID toAccountId, double amount) {
        return transferRaw(fromAccountId, toAccountId, BigDecimal.valueOf(amount), "E2E Test Transfer");
    }

    /**
     * Initiate async transfer and return immediately with PENDING status (no polling).
     */
    public TransactionDto transferAsync(UUID fromAccountId, UUID toAccountId, BigDecimal amount, String description) {
        return post("/transfer",
                new TransferRequest(fromAccountId, toAccountId, amount, description),
                TransactionDto.class, 202);
    }

    public TransactionDto transferAsync(UUID fromAccountId, UUID toAccountId, double amount) {
        return transferAsync(fromAccountId, toAccountId, BigDecimal.valueOf(amount), "E2E Test Transfer");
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

    /**
     * Poll until transaction reaches COMPLETED status or timeout.
     */
    public TransactionDto waitForCompletion(UUID transactionId, long timeoutMs) {
        long start = System.currentTimeMillis();
        while (System.currentTimeMillis() - start < timeoutMs) {
            TransactionDto tx = getTransaction(transactionId);
            if ("COMPLETED".equals(tx.status())) {
                return tx;
            }
            if ("FAILED".equals(tx.status()) || "BLOCKED".equals(tx.status())) {
                return tx;
            }
            try {
                Thread.sleep(POLL_INTERVAL_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Interrupted while waiting for transaction", e);
            }
        }
        throw new RuntimeException("Transaction " + transactionId + " did not complete within " + timeoutMs + "ms");
    }

    /**
     * Poll until transaction reaches any terminal state (COMPLETED, FAILED, BLOCKED).
     */
    public TransactionDto waitForTerminalState(UUID transactionId, long timeoutMs) {
        return waitForCompletion(transactionId, timeoutMs);
    }

    /**
     * Simple HttpResponse wrapper for simulating responses from async operations.
     */
    private static class SimpleHttpResponse implements HttpResponse<String> {
        private final int statusCode;
        private final String body;

        SimpleHttpResponse(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }

        @Override public int statusCode() { return statusCode; }
        @Override public String body() { return body; }
        @Override public java.net.http.HttpHeaders headers() { return java.net.http.HttpHeaders.of(java.util.Map.of(), (a, b) -> true); }
        @Override public java.util.Optional<HttpResponse<String>> previousResponse() { return java.util.Optional.empty(); }
        @Override public java.net.http.HttpRequest request() { return null; }
        @Override public java.util.Optional<javax.net.ssl.SSLSession> sslSession() { return java.util.Optional.empty(); }
        @Override public java.net.URI uri() { return null; }
        @Override public HttpClient.Version version() { return HttpClient.Version.HTTP_1_1; }
    }
}
