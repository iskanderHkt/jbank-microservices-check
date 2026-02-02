package kg.ademity.user_service.account.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import kg.ademity.user_service.account.entity.AccountType;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "Account details")
public record AccountResponse(
    @Schema(description = "Account ID", example = "323e4567-e89b-12d3-a456-426614174000")
    UUID id,

    @Schema(description = "User ID", example = "123e4567-e89b-12d3-a456-426614174000")
    UUID userId,

    @Schema(description = "Account number", example = "1234567890")
    String accountNumber,

    @Schema(description = "Account type", example = "CHECKING")
    AccountType accountType,

    @Schema(description = "Balance", example = "1500.50")
    BigDecimal balance,

    @Schema(description = "Currency", example = "USD")
    String currency,

    @Schema(description = "Is account active", example = "true")
    Boolean isActive,

    @Schema(description = "Created at")
    LocalDateTime createdAt,

    @Schema(description = "Updated at")
    LocalDateTime updatedAt
) {
}
