package kg.ademity.jbank.e2e.dto;

public record CreateAccountRequest(
        String accountType,
        String currency
) {
    public CreateAccountRequest(String accountType) {
        this(accountType, "USD");
    }
}
