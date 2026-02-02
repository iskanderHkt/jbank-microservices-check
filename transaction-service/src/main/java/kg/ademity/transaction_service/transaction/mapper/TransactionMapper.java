package kg.ademity.transaction_service.transaction.mapper;

import kg.ademity.transaction_service.transaction.dto.response.TransactionResponse;
import kg.ademity.transaction_service.transaction.entity.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

@Component
public class TransactionMapper {
    public TransactionResponse toResponse(Transaction transaction) {
        return new TransactionResponse(
                transaction.getId(),
                transaction.getFromAccountId() != null ? transaction.getFromAccountId() : null,
                transaction.getToAccountId() != null ? transaction.getToAccountId() : null,
                transaction.getAmount(),
                transaction.getType(),
                transaction.getStatus(),
                transaction.getDescription(),
                transaction.getCreatedAt(),
                transaction.getCompletedAt()
        );
    }

    public Page<TransactionResponse> toResponsePage(Page<Transaction> transactions) {
        return transactions.map(this::toResponse);
    }
}
