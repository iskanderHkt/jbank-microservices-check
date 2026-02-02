package kg.ademity.transaction_service.transaction.service;


import kg.ademity.transaction_service.transaction.annotation.ExecutionTime;
import kg.ademity.transaction_service.transaction.dto.request.BatchTransferRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransferRequest;
import kg.ademity.transaction_service.transaction.dto.response.DetailedBatchTransferResponse;
import kg.ademity.transaction_service.transaction.dto.response.FailedTransfer;
import kg.ademity.transaction_service.transaction.dto.response.TransactionResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
@Slf4j
@RequiredArgsConstructor
public class BatchTransactionServiceImpl implements BatchTransactionService {
    private final TransactionService transactionService;

    @Override
    @ExecutionTime("Batch Transfer - Virtual Threads")
    public DetailedBatchTransferResponse detailedBatchTransfer(BatchTransferRequest request) {
        log.info("Starting Batch Transfer for {} transactions", request.transfers().size());

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            record TransferTask(
                    TransferRequest request,
                    CompletableFuture<TransactionResponse> future
            ) {
            }

            List<TransferTask> tasks = request.transfers().stream()
                    .map(transfer -> new TransferTask(
                            transfer,
                            CompletableFuture.supplyAsync(
                                    () -> transactionService.transfer(transfer),
                                    executor
                            )
                    ))
                    .toList();

            List<TransactionResponse> successful = new ArrayList<>();
            List<FailedTransfer> failed = new ArrayList<>();

            for (TransferTask task : tasks) {
                try {
                    TransactionResponse response = task.future().join();
                    successful.add(response);
                } catch (Exception e) {
                    failed.add(FailedTransfer.from(task.request(), e));
                    log.error("Transfer failed: {} → {}, error: {}",
                            task.request().fromAccountId(),
                            task.request().toAccountId(),
                            e.getMessage());
                }
            }

            log.info("Batch completed: {} successful, {} failed",
                    successful.size(), failed.size());

            return new DetailedBatchTransferResponse(
                    request.transfers().size(),
                    successful.size(),
                    failed.size(),
                    successful,
                    failed
            );
        }
    }
}
