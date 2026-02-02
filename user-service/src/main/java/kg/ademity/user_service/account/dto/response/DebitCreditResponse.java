package kg.ademity.user_service.account.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Response for atomic debit/credit operations")
public record DebitCreditResponse(
    @Schema(description = "Account ID")
    UUID accountId,

    @Schema(description = "New balance after operation")
    BigDecimal newBalance,

    @Schema(description = "Whether the operation was successful")
    boolean success,

    @Schema(description = "Message describing the result")
    String message
) {}
