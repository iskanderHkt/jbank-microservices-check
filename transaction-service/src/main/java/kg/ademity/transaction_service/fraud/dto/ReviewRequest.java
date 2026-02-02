package kg.ademity.transaction_service.fraud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import kg.ademity.transaction_service.fraud.model.FraudDecision;

/**
 * Request for admin to approve or reject a transaction under manual review.
 */
public record ReviewRequest(
        @NotNull(message = "Decision is required")
        FraudDecision decision,

        @NotBlank(message = "Comment is required")
        String comment
) {
}
