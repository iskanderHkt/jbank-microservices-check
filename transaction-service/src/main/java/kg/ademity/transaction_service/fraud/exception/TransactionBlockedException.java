package kg.ademity.transaction_service.fraud.exception;

import kg.ademity.transaction_service.fraud.model.FraudCheckResult;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exception thrown when a transaction is blocked by fraud detection.
 */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class TransactionBlockedException extends RuntimeException {

    private final FraudCheckResult fraudCheckResult;

    public TransactionBlockedException(FraudCheckResult result) {
        super("Transaction blocked by fraud detection system. Score: " + result.totalScore());
        this.fraudCheckResult = result;
    }

    public FraudCheckResult getFraudCheckResult() {
        return fraudCheckResult;
    }
}
