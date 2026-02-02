package kg.ademity.transaction_service.transaction.client.dto;

// Client DTOs (копии из user-service для десериализации)
import java.math.BigDecimal;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        UUID userId,
        String accountNumber,
        String accountType,
        BigDecimal balance,
        String currency,
        Boolean isActive
) {}