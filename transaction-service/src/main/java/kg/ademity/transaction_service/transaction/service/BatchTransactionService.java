package kg.ademity.transaction_service.transaction.service;


import kg.ademity.transaction_service.transaction.dto.request.BatchTransferRequest;
import kg.ademity.transaction_service.transaction.dto.response.DetailedBatchTransferResponse;

public interface BatchTransactionService {

    DetailedBatchTransferResponse detailedBatchTransfer(BatchTransferRequest batchTransferRequest);
}
