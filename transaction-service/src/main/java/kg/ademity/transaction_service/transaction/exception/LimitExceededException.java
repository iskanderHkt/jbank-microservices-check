package kg.ademity.transaction_service.transaction.exception;

import java.math.BigDecimal;
import java.util.UUID;

public class LimitExceededException extends RuntimeException {
    public LimitExceededException(UUID accountId, BigDecimal amount, BigDecimal limit) {
        super(String.format(
                "Transaction amount %s exceeds single transaction limit %s for account %s",
                amount, limit, accountId));
    }
}
