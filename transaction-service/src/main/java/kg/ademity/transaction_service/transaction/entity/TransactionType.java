package kg.ademity.transaction_service.transaction.entity;

public enum TransactionType {
    TRANSFER,   // fromAccount → toAccount
    DEPOSIT,    // null → toAccount
    WITHDRAWAL  // fromAccount → null
}