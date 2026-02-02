package kg.ademity.transaction_service.transaction.dto.response;

import java.util.List;

public record BatchTransferResponse(
        int totalProcessed,
        List<TransactionResponse> results
) {
}
