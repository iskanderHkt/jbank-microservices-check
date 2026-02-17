package kg.ademity.jbank.e2e.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record TransactionDepositRequest(
        UUID toAccountId,
        BigDecimal amount,
        String description
) {}
