package kg.ademity.jbank.e2e.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record AccountDto(
        UUID id,
        UUID userId,
        String accountNumber,
        String accountType,
        BigDecimal balance,
        String currency,
        Boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
