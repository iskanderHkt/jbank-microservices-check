package kg.ademity.transaction_service.transaction.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.ademity.transaction_service.transaction.dto.request.TransactionDepositRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransactionFilterRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransactionWithdrawRequest;
import kg.ademity.transaction_service.transaction.dto.request.TransferRequest;
import kg.ademity.transaction_service.transaction.dto.response.TransactionResponse;
import kg.ademity.transaction_service.transaction.service.TransactionService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/transactions")
@RequiredArgsConstructor
@Tag(name = "Transactions", description = "Transaction operations")
public class TransactionController {

    private final TransactionService transactionService;

    @PostMapping("/transfer")
    @Operation(summary = "Transfer between accounts (async)")
    public ResponseEntity<TransactionResponse> transfer(@Valid @RequestBody TransferRequest request) {
        TransactionResponse response = transactionService.initiateTransfer(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @PostMapping("/deposit")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Deposit to account")
    public TransactionResponse deposit(@Valid @RequestBody TransactionDepositRequest request) {
        return transactionService.deposit(request);
    }

    @PostMapping("/withdraw")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Withdraw from account")
    public TransactionResponse withdraw(@Valid @RequestBody TransactionWithdrawRequest request) {
        return transactionService.withdraw(request);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get transaction by ID")
    public TransactionResponse findById(@PathVariable UUID id) {
        return transactionService.findById(id);
    }

    @GetMapping("/account/{accountId}")
    @Operation(summary = "Get transaction history for account")
    public Page<TransactionResponse> findByAccountId(
            @PathVariable UUID accountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return transactionService.findByAccountId(accountId, PageRequest.of(page, size, Sort.by("createdAt").descending()));
    }

    @GetMapping("/filter")
    @Operation(summary = "Get transactions with filters")
    public Page<TransactionResponse> findWithFilters(@Valid TransactionFilterRequest filter) {
        return transactionService.findWithFilters(filter);
    }
}