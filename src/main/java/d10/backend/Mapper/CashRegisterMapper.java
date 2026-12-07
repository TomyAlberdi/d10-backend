package d10.backend.Mapper;

import d10.backend.DTO.CashRegister.CashRegisterDTO;
import d10.backend.DTO.CashRegister.CashRegisterTransactionDTO;
import d10.backend.DTO.CashRegister.CreateCashRegisterTransactionDTO;
import d10.backend.Model.CashRegister;
import d10.backend.Model.CashRegisterTransaction;

import java.time.LocalDateTime;
import java.util.List;

public class CashRegisterMapper {

    private CashRegisterMapper() {
        // Utility class
    }

    public static CashRegisterDTO toDTO(CashRegister cashRegister) {
        if (cashRegister == null) {
            return new CashRegisterDTO(0.0, null);
        }
        return new CashRegisterDTO(cashRegister.getCurrentAmount(), cashRegister.getType());
    }

    public static CashRegisterTransaction toEntity(CreateCashRegisterTransactionDTO dto) {
        CashRegisterTransaction transaction = new CashRegisterTransaction();
        transaction.setAmount(dto.getAmount());
        transaction.setType(dto.getType());
        transaction.setDescription(dto.getDescription());
        transaction.setDateTime(LocalDateTime.now());
        transaction.setRegisterType(dto.getRegisterType());
        return transaction;
    }

    public static void updateFromDTO(CashRegisterTransaction transaction, CreateCashRegisterTransactionDTO dto) {
        transaction.setAmount(dto.getAmount());
        transaction.setType(dto.getType());
        transaction.setDescription(dto.getDescription());
        // The register is set by CashRegisterService, which also moves the
        // amounts between registers and keeps USD apart. The tags are also
        // set there, once checked to exist.
    }

    public static CashRegisterTransactionDTO toDTO(CashRegisterTransaction transaction) {
        if (transaction == null) {
            return null;
        }
        return new CashRegisterTransactionDTO(
                transaction.getId(),
                transaction.getAmount(),
                transaction.getType(),
                transaction.getDescription(),
                transaction.getDateTime(),
                transaction.getRegisterType(),
                transaction.getInvoiceId(),
                transaction.getInvoiceNumber(),
                transaction.getTagIds() != null ? transaction.getTagIds() : List.of()
        );
    }

}

