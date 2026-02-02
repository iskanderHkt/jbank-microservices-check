package kg.ademity.transaction_service.transaction.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.math.BigDecimal;
import java.util.UUID;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(UUID accountId, BigDecimal requested, BigDecimal available) {
        super(String.format("Insufficient funds on account %s: requested %s, available %s",
                accountId, requested, available));
    }
}
