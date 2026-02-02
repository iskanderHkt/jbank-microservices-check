package kg.ademity.transaction_service.transaction.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.ademity.transaction_service.transaction.dto.request.BatchTransferRequest;
import kg.ademity.transaction_service.transaction.dto.response.DetailedBatchTransferResponse;
import kg.ademity.transaction_service.transaction.service.BatchTransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/transactions/batch")
@RequiredArgsConstructor
@Tag(name = "Batch Transactions", description = "Batch transaction operations")
public class BatchTransactionController {
    private final BatchTransactionService batchTransactionService;

    @PostMapping("/transfer-virtual")
    @Operation(summary = "Batch Transfer", description = "Process multiple parallel transfers (virtual threads)")
    @ApiResponse(responseCode = "200", description = "Batch successful")
    public ResponseEntity<DetailedBatchTransferResponse> detailedBatchTransfer(@Valid @RequestBody BatchTransferRequest request) {

        DetailedBatchTransferResponse batchTransferResponse = batchTransactionService.detailedBatchTransfer(request);

        return ResponseEntity.ok(batchTransferResponse);
    }
}
