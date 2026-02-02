package kg.ademity.user_service.account.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import kg.ademity.user_service.account.entity.AccountType;

import java.math.BigDecimal;

@Schema(description = "Request to create a new account")
public record AccountCreateRequest(
    @Schema(description = "Account type", example = "CHECKING", required = true)
    @NotNull(message = "Account type is required")
    AccountType accountType,

    @Schema(description = "Currency", example = "USD", required = true)
    @NotBlank(message = "Currency is required")
    @Size(min = 3, max = 3, message = "Currency must be 3 characters (e.g. USD)")
    String currency,

    @Schema(description = "Initial balance", example = "1000.00")
    @DecimalMin(value = "0.0", message = "Balance must be non-negative")
    BigDecimal initialBalance
) {}
