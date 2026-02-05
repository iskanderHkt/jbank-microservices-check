package kg.ademity.jbank.e2e.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record TransactionWithdrawRequest(
        UUID fromAccountId,
        BigDecimal amount,
        String description
) {}
