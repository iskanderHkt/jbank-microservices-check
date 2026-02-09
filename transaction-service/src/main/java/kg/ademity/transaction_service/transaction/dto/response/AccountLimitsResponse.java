package kg.ademity.transaction_service.transaction.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountLimitsResponse(
        UUID accountId,
        BigDecimal singleTxLimit,
        BigDecimal dailyLimit,
        String currency
) {}
