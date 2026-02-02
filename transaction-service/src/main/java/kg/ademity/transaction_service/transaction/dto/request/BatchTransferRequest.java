package kg.ademity.transaction_service.transaction.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

@Schema(
        description = "Batch Transfer Example",
        example = """
                {
                  "transfers": [
                    {
                      "fromAccountId": "acc22222-2222-2222-2222-222222222221",
                      "toAccountId": "acc11111-1111-1111-1111-111111111112",
                      "amount": 3500.00,
                      "description": "Bob → Alice checking account"
                    },
                    {
                      "fromAccountId": "acc22222-2222-2222-2222-222222222221",
                      "toAccountId": "acc11111-1111-1111-1111-111111111113",
                      "amount": 2200.00,
                      "description": "Bob → Alice savings account"
                    },
                    {
                      "fromAccountId": "acc22222-2222-2222-2222-222222222221",
                      "toAccountId": "acc11111-1111-1111-1111-111111111111",
                      "amount": 4800.00,
                      "description": "Bob → Alice credit account"
                    },
                    {
                      "fromAccountId": "acc22222-2222-2222-2222-222222222221",
                      "toAccountId": "acc33333-3333-3333-3333-333333333331",
                      "amount": 1500.00,
                      "description": "Bob → Charlie checking account"
                    },
                    {
                      "fromAccountId": "acc22222-2222-2222-2222-222222222221",
                      "toAccountId": "acc33333-3333-3333-3333-333333333332",
                      "amount": 4200.00,
                      "description": "Bob → Charlie savings account"
                    },
                    {
                      "fromAccountId": "acc22222-2222-2222-2222-222222222221",
                      "toAccountId": "acc33333-3333-3333-3333-333333333333",
                      "amount": 2900.00,
                      "description": "Bob → Charlie credit account"
                    }
                  ]
                }
                """)
public record BatchTransferRequest(
        @Valid
//        @JsonProperty("transfers")
        @NotEmpty(message = "Transfers list can't be empty")
        List<TransferRequest> transfers
) {
}
