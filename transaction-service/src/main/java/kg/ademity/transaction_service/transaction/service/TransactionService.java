package kg.ademity.transaction_service.transaction.service;


import kg.ademity.transaction_service.transaction.dto.request.TransactionDepositRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransactionFilterRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransactionWithdrawRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransferRequest;
import kg.ademity.transaction_service.transaction.dto.response.TransactionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface TransactionService {
    TransactionResponse transfer(TransferRequest request);

    TransactionResponse initiateTransfer(TransferRequest request);

    TransactionResponse deposit(TransactionDepositRequest request);

    TransactionResponse withdraw(TransactionWithdrawRequest request);

    TransactionResponse findById(UUID id);

    Page<TransactionResponse> findByAccountId(UUID accountId, Pageable pageable);

    Page<TransactionResponse> findWithFilters(TransactionFilterRequest filter);
}
