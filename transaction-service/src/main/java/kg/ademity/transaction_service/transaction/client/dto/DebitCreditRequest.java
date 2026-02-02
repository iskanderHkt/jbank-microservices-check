package kg.ademity.transaction_service.transaction.client.dto;

import java.math.BigDecimal;

public record DebitCreditRequest(BigDecimal amount) {}