package d10.backend.DTO.CashRegister;

import java.util.List;

import d10.backend.Model.CashRegister;
import d10.backend.Model.CashRegisterTransaction;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CreateCashRegisterTransactionDTO {

    private Double amount;

    private CashRegisterTransaction.TransactionType type;

    private String description;

    private CashRegister.CashRegisterType registerType;

    /**
     * Ids of the transaction's tags. On an update, null keeps the current
     * ones and an empty list removes them all.
     */
    private List<String> tagIds;

}

