package kg.ademity.user_service.account.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kg.ademity.user_service.account.dto.request.*;
import kg.ademity.user_service.account.dto.response.AccountLimitsResponse;
import kg.ademity.user_service.account.dto.response.AccountResponse;
import kg.ademity.user_service.account.dto.response.DebitCreditResponse;
import kg.ademity.user_service.account.service.AccountService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
@Tag(name = "Accounts", description = "Bank account management APIs")
public class AccountController {

    private final AccountService accountService;

    // ==================== GET ENDPOINTS ====================

    @GetMapping("/user/{userId}")
    @Operation(
        summary = "Get user accounts",
        description = "Retrieves all accounts for a specific user"
    )
    @ApiResponse(responseCode = "200", description = "Accounts retrieved successfully")
    public ResponseEntity<List<AccountResponse>> getUserAccounts(
            @Parameter(description = "User ID") @PathVariable UUID userId) {

        List<AccountResponse> accounts = accountService.findByUserId(userId);
        return ResponseEntity.ok(accounts);
    }

    @GetMapping("/{accountId}")
    @Operation(
        summary = "Get account by ID",
        description = "Retrieves account details by account ID"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Account found"),
        @ApiResponse(responseCode = "404", description = "Account not found")
    })
    public ResponseEntity<AccountResponse> getAccount(
            @Parameter(description = "Account ID") @PathVariable UUID accountId) {

        AccountResponse account = accountService.findById(accountId);
        return ResponseEntity.ok(account);
    }

    // ==================== CREATE ENDPOINT ====================

    @PostMapping("/user/{userId}")
    @Operation(
        summary = "Create account",
        description = "Creates a new account for a user"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "201", description = "Account created successfully"),
        @ApiResponse(responseCode = "404", description = "User not found"),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<AccountResponse> createAccount(
            @Parameter(description = "User ID") @PathVariable UUID userId,
            @Valid @RequestBody AccountCreateRequest request) {

        AccountResponse account = accountService.create(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(account);
    }

    // ==================== DEPOSIT/WITHDRAW ENDPOINTS ====================

    @PostMapping("/{accountId}/deposit")
    @Operation(
        summary = "Deposit money",
        description = "Deposits money into the account"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Deposit successful"),
        @ApiResponse(responseCode = "404", description = "Account not found"),
        @ApiResponse(responseCode = "400", description = "Invalid amount")
    })
    public ResponseEntity<AccountResponse> deposit(
            @Parameter(description = "Account ID") @PathVariable UUID accountId,
            @Valid @RequestBody AccountDepositRequest request) {

        AccountResponse account = accountService.deposit(accountId, request);
        return ResponseEntity.ok(account);
    }

    @PostMapping("/{accountId}/withdraw")
    @Operation(
        summary = "Withdraw money",
        description = "Withdraws money from the account"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Withdrawal successful"),
        @ApiResponse(responseCode = "404", description = "Account not found"),
        @ApiResponse(responseCode = "400", description = "Invalid amount or insufficient funds")
    })
    public ResponseEntity<AccountResponse> withdraw(
            @Parameter(description = "Account ID") @PathVariable UUID accountId,
            @Valid @RequestBody AccountWithdrawRequest request) {

        AccountResponse account = accountService.withdraw(accountId, request);
        return ResponseEntity.ok(account);
    }

    // ==================== INTERNAL API FOR FEIGN ====================

    @GetMapping("/{accountId}/exists")
    @Operation(
        summary = "Check if account exists",
        description = "Internal endpoint for transaction-service"
    )
    @ApiResponse(responseCode = "200", description = "Returns true/false")
    public boolean existsById(
            @Parameter(description = "Account ID") @PathVariable UUID accountId) {
        return accountService.existsById(accountId);
    }

    @GetMapping("/{accountId}/active")
    @Operation(
        summary = "Check if account is active",
        description = "Internal endpoint for transaction-service"
    )
    @ApiResponse(responseCode = "200", description = "Returns true/false")
    public boolean isActive(
            @Parameter(description = "Account ID") @PathVariable UUID accountId) {
        return accountService.isActive(accountId);
    }

    @PostMapping("/{accountId}/debit")
    @Operation(
        summary = "Atomic debit",
        description = "Internal endpoint for transaction-service - atomic debit operation"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Operation result")
    })
    public DebitCreditResponse debit(
            @Parameter(description = "Account ID") @PathVariable UUID accountId,
            @Valid @RequestBody DebitCreditRequest request) {
        return accountService.debitAtomic(accountId, request);
    }

    @PostMapping("/{accountId}/credit")
    @Operation(
        summary = "Atomic credit",
        description = "Internal endpoint for transaction-service - atomic credit operation"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Operation result")
    })
    public DebitCreditResponse credit(
            @Parameter(description = "Account ID") @PathVariable UUID accountId,
            @Valid @RequestBody DebitCreditRequest request) {
        return accountService.creditAtomic(accountId, request);
    }

    // ==================== DELETE ENDPOINT ====================

    @DeleteMapping("/{accountId}")
    @Operation(
        summary = "Delete account",
        description = "Deletes an account (balance must be 0)"
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "204", description = "Account deleted successfully"),
        @ApiResponse(responseCode = "404", description = "Account not found"),
        @ApiResponse(responseCode = "400", description = "Cannot delete account with positive balance")
    })
    public ResponseEntity<Void> deleteAccount(
            @Parameter(description = "Account ID") @PathVariable UUID accountId) {

        accountService.delete(accountId);
        return ResponseEntity.noContent().build();
    }

    // ==================== ACCOUNT LIMITS ENDPOINTS ====================

    @GetMapping("/{accountId}/limits")
    public ResponseEntity<AccountLimitsResponse> getLimits(@PathVariable UUID accountId) {
        return ResponseEntity.ok(accountService.getLimits(accountId));
    }

    @PutMapping("/{accountId}/limits")
    public ResponseEntity<AccountLimitsResponse> updateLimits(
            @PathVariable UUID accountId,
            @Valid @RequestBody AccountLimitsUpdateRequest request) {
        return ResponseEntity.ok(accountService.updateLimits(accountId, request));
    }

}
