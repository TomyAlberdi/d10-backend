package d10.backend.Repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import d10.backend.Model.CashRegister;
import d10.backend.Model.CashRegisterTransaction;

/**
 * The paginated, filtered listing is built with criteria in
 * CashRegisterService, since its filters combine freely.
 */
@Repository
public interface CashRegisterTransactionRepository extends MongoRepository<CashRegisterTransaction, String> {

    List<CashRegisterTransaction> findByDateTimeBetweenOrderByDateTimeAsc(LocalDateTime start, LocalDateTime end);

    List<CashRegisterTransaction> findByDateTimeBetweenAndRegisterTypeOrderByDateTimeAsc(LocalDateTime start, LocalDateTime end, CashRegister.CashRegisterType registerType);

    List<CashRegisterTransaction> findByDateTimeBetweenAndRegisterTypeNotOrderByDateTimeAsc(LocalDateTime start, LocalDateTime end, CashRegister.CashRegisterType registerType);

    List<CashRegisterTransaction> findByInvoiceIdOrderByDateTimeAsc(String invoiceId);

}
