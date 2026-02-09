package kg.ademity.user_service.account.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record AccountLimitsUpdateRequest(
        @NotNull @DecimalMin("0.01") BigDecimal singleTxLimit,
        @NotNull @DecimalMin("0.01") BigDecimal dailyLimit
) {
}