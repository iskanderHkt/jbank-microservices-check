package kg.ademity.transaction_service.transaction.client.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record DebitCreditResponse(
        UUID accountId,
        BigDecimal newBalance,
        boolean success,
        String message
) {}