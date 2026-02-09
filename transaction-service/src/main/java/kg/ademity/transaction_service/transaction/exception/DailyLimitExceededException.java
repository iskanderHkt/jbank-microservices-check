package kg.ademity.transaction_service.transaction.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.math.BigDecimal;
import java.util.UUID;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class DailyLimitExceededException extends RuntimeException {
    public DailyLimitExceededException(UUID accountId, BigDecimal dailySpent, BigDecimal amount, BigDecimal dailyLimit) {
        super(String.format(
                "Daily limit exceeded for account %s: spent today %s + requested %s > limit %s",
                accountId, dailySpent, amount, dailyLimit));
    }
}
