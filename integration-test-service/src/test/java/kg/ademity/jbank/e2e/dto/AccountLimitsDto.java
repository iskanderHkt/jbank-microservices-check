package kg.ademity.jbank.e2e.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record AccountLimitsDto(
        UUID accountId,
        BigDecimal singleTxLimit,
        BigDecimal dailyLimit,
        String currency
) {}
