package kg.ademity.transaction_service.transaction.controller;

import kg.ademity.transaction_service.transaction.client.fraud.FraudCheckResponse;
import kg.ademity.transaction_service.transaction.dto.response.ErrorResponse;
import kg.ademity.transaction_service.transaction.dto.response.FraudErrorResponse;
import kg.ademity.transaction_service.transaction.exception.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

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
        FraudCheckResponse result = e.getFraudCheckResponse();
        return new FraudErrorResponse(
                403,
                "Transaction blocked by fraud detection system",
                result.decision().name(),
                result.totalScore(),
                result.triggeredRules().stream()
                        .map(r -> r.ruleType() + " (" + r.score() + " points)")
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

    @ExceptionHandler(LimitExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleLimitExceeded(LimitExceededException e) {
        return new ErrorResponse(400, e.getMessage(), LocalDateTime.now());
    }

    @ExceptionHandler(DailyLimitExceededException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleDailyLimitExceeded(DailyLimitExceededException e) {
        return new ErrorResponse(400, e.getMessage(), LocalDateTime.now());
    }
}