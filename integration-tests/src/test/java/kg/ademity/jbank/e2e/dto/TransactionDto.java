package kg.ademity.jbank.e2e.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record TransactionDto(
        UUID id,
        UUID fromAccountId,
        UUID toAccountId,
        BigDecimal amount,
        String type,
        String status,
        String description,
        LocalDateTime createdAt,
        LocalDateTime completedAt
) {}
