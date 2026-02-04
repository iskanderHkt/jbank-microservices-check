package kg.ademity.transaction_service.transaction.exception;

import kg.ademity.transaction_service.transaction.client.fraud.FraudCheckResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception thrown when a transaction is blocked by fraud detection.
 */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class TransactionBlockedException extends RuntimeException {

    private final FraudCheckResponse fraudCheckResponse;

    public TransactionBlockedException(FraudCheckResponse response) {
        super("Transaction blocked by fraud detection system. Score: " + response.totalScore());
        this.fraudCheckResponse = response;
    }

    public FraudCheckResponse getFraudCheckResponse() {
        return fraudCheckResponse;
    }
}
