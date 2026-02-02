package kg.ademity.transaction_service.transaction.controller;

import kg.ademity.transaction_service.fraud.dto.FraudErrorResponse;
import kg.ademity.transaction_service.fraud.exception.TransactionBlockedException;
import kg.ademity.transaction_service.fraud.model.FraudCheckResult;
import kg.ademity.transaction_service.transaction.dto.response.ErrorResponse;
import kg.ademity.transaction_service.transaction.exception.InsufficientFundsException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import kg.ademity.transaction_service.transaction.exception.AccountNotFoundException;
import kg.ademity.transaction_service.transaction.exception.TransactionNotFoundException;
import kg.ademity.transaction_service.transaction.exception.SameAccountTransferException;
import java.time.LocalDateTime;
import java.util.stream.Collectors;

@RestControllerAdvice
public class TransactionControllerAdvice {

    @ExceptionHandler(AccountNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleAccountNotFound(AccountNotFoundException e) {
        return new ErrorResponse(404, e.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(TransactionNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleTransactionNotFound(TransactionNotFoundException e) {
        return new ErrorResponse(404, e.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(SameAccountTransferException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleSameAccountTransfer(SameAccountTransferException e) {
        return new ErrorResponse(400, e.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(InsufficientFundsException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleInsufficientFunds(InsufficientFundsException e) {
        return new ErrorResponse(400, e.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(TransactionBlockedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public FraudErrorResponse handleTransactionBlocked(TransactionBlockedException e) {
        FraudCheckResult result = e.getFraudCheckResult();
        return new FraudErrorResponse(
                403,
                "Transaction blocked by fraud detection system",
                result.decision(),
                result.totalScore(),
                result.getActiveRules().stream()
                        .map(r -> r.ruleType().name() + " (" + r.score() + " points)")
                        .toList(),
                LocalDateTime.now()
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining(", "));
        return new ErrorResponse(400, message, LocalDateTime.now());
    }
}