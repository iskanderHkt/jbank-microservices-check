package kg.ademity.jbank.e2e.dto;

import java.math.BigDecimal;

public record DepositRequest(
        BigDecimal amount
) {}
