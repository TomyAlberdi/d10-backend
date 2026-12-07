package d10.backend.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import d10.backend.DTO.CashRegister.CashRegisterDTO;
import d10.backend.DTO.CashRegister.CashRegisterDailyTotalsDTO;
import d10.backend.DTO.CashRegister.CashRegisterTransactionDTO;
import d10.backend.DTO.CashRegister.CreateCashRegisterTransactionDTO;
import d10.backend.Exception.ResourceNotFoundException;
import d10.backend.Mapper.CashRegisterMapper;
import d10.backend.Model.CashRegister;
import d10.backend.Model.CashRegisterTransaction;
import d10.backend.Model.Invoice;
import d10.backend.Repository.CashRegisterRepository;
import d10.backend.Repository.CashRegisterTransactionRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CashRegisterService {

    private final CashRegisterRepository cashRegisterRepository;
    private final CashRegisterTransactionRepository transactionRepository;
    private final TransactionTagService transactionTagService;
    private final MongoTemplate mongoTemplate;

    private CashRegister getOrCreateRegister(CashRegister.CashRegisterType type) {
        // Exhaustive switch: a new register type fails to compile until it is
        // given its own document id, instead of silently reusing the USD one.
        String id = switch (type) {
            case PAPER -> CashRegister.PAPER_CASH_REGISTER_ID;
            case DIGITAL -> CashRegister.DIGITAL_CASH_REGISTER_ID;
            case USD -> CashRegister.USD_CASH_REGISTER_ID;
        };
        Optional<CashRegister> existing = cashRegisterRepository.findById(id);
        if (existing.isPresent()) {
            return existing.get();
        }
        CashRegister cashRegister = new CashRegister(id, 0.0, type);
        return cashRegisterRepository.save(cashRegister);
    }

    public CashRegisterDTO getCurrentAmount(CashRegister.CashRegisterType type) {
        return CashRegisterMapper.toDTO(getOrCreateRegister(type));
    }

    public CashRegisterTransactionDTO createTransaction(CreateCashRegisterTransactionDTO dto) {
        validateAmount(dto.getAmount());
        List<String> tagIds = transactionTagService.resolveTagIds(dto.getTagIds());
        CashRegister register = getOrCreateRegister(dto.getRegisterType());

        double signedAmount = getSignedAmount(dto.getAmount(), dto.getType());
        register.setCurrentAmount(register.getCurrentAmount() + signedAmount);
        cashRegisterRepository.save(register);

        CashRegisterTransaction transaction = CashRegisterMapper.toEntity(dto);
        transaction.setTagIds(tagIds);
        transaction = transactionRepository.save(transaction);
        return CashRegisterMapper.toDTO(transaction);
    }

    /**
     * Records money a sale brought in (IN) or gave back (OUT), linked to the
     * sale so each one can list the other. Payments (IN) get the sale tag;
     * refunds (OUT) are left untagged.
     */
    public CashRegisterTransaction createInvoiceTransaction(Invoice invoice, double amount,
            CashRegister.CashRegisterType registerType, CashRegisterTransaction.TransactionType type) {
        validateAmount(amount);
        CashRegister register = getOrCreateRegister(registerType);
        register.setCurrentAmount(register.getCurrentAmount() + getSignedAmount(amount, type));
        cashRegisterRepository.save(register);

        CashRegisterTransaction transaction = new CashRegisterTransaction();
        transaction.setAmount(amount);
        transaction.setType(type);
        transaction.setDescription((type == CashRegisterTransaction.TransactionType.OUT ? "Devolución venta #" : "Venta #")
                + invoice.getInvoiceNumber());
        transaction.setDateTime(LocalDateTime.now());
        transaction.setRegisterType(registerType);
        transaction.setInvoiceId(invoice.getId());
        transaction.setInvoiceNumber(invoice.getInvoiceNumber());
        if (type == CashRegisterTransaction.TransactionType.IN) {
            transaction.setTagIds(new ArrayList<>(List.of(transactionTagService.getOrCreateSaleTag().getId())));
        }
        return transactionRepository.save(transaction);
    }

    /** Transactions linked to a sale, oldest first. */
    public List<CashRegisterTransaction> findEntitiesByInvoiceId(String invoiceId) {
        return transactionRepository.findByInvoiceIdOrderByDateTimeAsc(invoiceId);
    }

    public List<CashRegisterTransactionDTO> findByInvoiceId(String invoiceId) {
        return findEntitiesByInvoiceId(invoiceId).stream()
                .map(CashRegisterMapper::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Net amount a sale's transactions left in each register (IN − OUT),
     * keyed by register. Untyped transactions count as PAPER.
     */
    public Map<CashRegister.CashRegisterType, Double> netCollectedByRegister(String invoiceId) {
        Map<CashRegister.CashRegisterType, Double> net = new EnumMap<>(CashRegister.CashRegisterType.class);
        for (CashRegisterTransaction t : findEntitiesByInvoiceId(invoiceId)) {
            net.merge(registerTypeOf(t), getSignedAmount(t.getAmount(), t.getType()), Double::sum);
        }
        return net;
    }

    /**
     * Edits the direction, amount, description, register and tags of a
     * transaction. The old amount is taken back from the register it was
     * recorded in and the new one applied to the register it ends up in, the
     * same one unless it moves between cash and digital. USD holds another
     * currency, so a transaction never moves in or out of it.
     */
    public CashRegisterTransactionDTO updateTransaction(String id, CreateCashRegisterTransactionDTO dto) {
        validateAmount(dto.getAmount());
        if (dto.getType() == null) {
            throw new IllegalArgumentException("El tipo de transacción es obligatorio.");
        }
        CashRegisterTransaction existing = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transacción de caja con ID " + id + " no encontrada."));

        CashRegister.CashRegisterType oldType = registerTypeOf(existing);
        CashRegister.CashRegisterType newType = dto.getRegisterType() != null ? dto.getRegisterType() : oldType;
        if (oldType != newType
                && (oldType == CashRegister.CashRegisterType.USD || newType == CashRegister.CashRegisterType.USD)) {
            throw new IllegalArgumentException("Una transacción no puede pasar de USD a pesos ni de pesos a USD.");
        }
        // Checked before any register moves, so an unknown tag changes nothing.
        List<String> tagIds = dto.getTagIds() != null
                ? transactionTagService.resolveTagIds(dto.getTagIds())
                : existing.getTagIds();

        double oldSigned = getSignedAmount(existing.getAmount(), existing.getType());
        double newSigned = getSignedAmount(dto.getAmount(), dto.getType());

        CashRegister oldRegister = getOrCreateRegister(oldType);
        if (oldType == newType) {
            oldRegister.setCurrentAmount(oldRegister.getCurrentAmount() - oldSigned + newSigned);
            cashRegisterRepository.save(oldRegister);
        } else {
            CashRegister newRegister = getOrCreateRegister(newType);
            oldRegister.setCurrentAmount(oldRegister.getCurrentAmount() - oldSigned);
            newRegister.setCurrentAmount(newRegister.getCurrentAmount() + newSigned);
            cashRegisterRepository.save(oldRegister);
            cashRegisterRepository.save(newRegister);
        }

        CashRegisterMapper.updateFromDTO(existing, dto);
        existing.setRegisterType(newType);
        existing.setTagIds(tagIds);
        existing = transactionRepository.save(existing);

        return CashRegisterMapper.toDTO(existing);
    }

    public void deleteTransaction(String id) {
        CashRegisterTransaction existing = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transacción de caja con ID " + id + " no encontrada."));

        CashRegister register = getOrCreateRegister(registerTypeOf(existing));
        double oldSigned = getSignedAmount(existing.getAmount(), existing.getType());
        register.setCurrentAmount(register.getCurrentAmount() - oldSigned);
        cashRegisterRepository.save(register);

        transactionRepository.deleteById(id);
    }

    public List<CashRegisterTransactionDTO> listTransactionsByDate(LocalDate date, CashRegister.CashRegisterType type) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = LocalDateTime.of(date, LocalTime.MAX);
        List<CashRegisterTransaction> transactions;
        if (type != null) {
            transactions = transactionRepository
                    .findByDateTimeBetweenAndRegisterTypeOrderByDateTimeAsc(start, end, type);
        } else {
            transactions = transactionRepository
                    .findByDateTimeBetweenOrderByDateTimeAsc(start, end);
        }
        return transactions.stream()
                .map(CashRegisterMapper::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Calculate aggregated totals for the given date (and optional type filter).
     * NOTE: USD register transactions are EXCLUDED from the totals.
     */
    public CashRegisterDailyTotalsDTO getDailyTotals(LocalDate date, CashRegister.CashRegisterType type) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = LocalDateTime.of(date, LocalTime.MAX);
        List<CashRegisterTransaction> transactions;
        
        // If no type specified, get transactions from all registers except USD
        if (type == null) {
            transactions = transactionRepository.findByDateTimeBetweenAndRegisterTypeNotOrderByDateTimeAsc(start, end, CashRegister.CashRegisterType.USD);
        } else {
            // If USD type is requested, return 0 totals (USD is excluded)
            if (type == CashRegister.CashRegisterType.USD) {
                return new CashRegisterDailyTotalsDTO(0.0, 0.0);
            }
            // Otherwise, get transactions for the specified type
            transactions = transactionRepository.findByDateTimeBetweenAndRegisterTypeOrderByDateTimeAsc(start, end, type);
        }
        
        double inTotal = 0.0;
        double outTotal = 0.0;
        for (CashRegisterTransaction t : transactions) {
            if (t.getType() == CashRegisterTransaction.TransactionType.IN) {
                inTotal += t.getAmount() != null ? t.getAmount() : 0;
            } else if (t.getType() == CashRegisterTransaction.TransactionType.OUT) {
                outTotal += t.getAmount() != null ? t.getAmount() : 0;
            }
        }
        return new CashRegisterDailyTotalsDTO(inTotal, outTotal);
    }

    /**
     * Transactions written before the registers were split carry no register
     * type; they belong to the cash (PAPER) register.
     */
    private static CashRegister.CashRegisterType registerTypeOf(CashRegisterTransaction transaction) {
        return transaction.getRegisterType() != null
                ? transaction.getRegisterType()
                : CashRegister.CashRegisterType.PAPER;
    }

    private static void validateAmount(Double amount) {
        if (amount == null || amount <= 0) {
            throw new IllegalArgumentException("El monto de la transacción debe ser mayor a 0.");
        }
    }

    private double getSignedAmount(Double amount, CashRegisterTransaction.TransactionType type) {
        if (type == CashRegisterTransaction.TransactionType.OUT) {
            return -amount;
        }
        return amount;
    }

    /**
     * Returns paginated transactions for a given date range, optional register type
     * (PAPER/DIGITAL/USD), optional direction (IN/OUT) and optional tags.
     * With tags, a transaction is listed if it has any of them.
     * Default page size is 50.
     * If date is null, returns all transactions.
     * Transactions are ordered by date with most recent first.
     */
    public Page<CashRegisterTransactionDTO> listTransactionsPaginated(
            LocalDate date,
            CashRegister.CashRegisterType type,
            CashRegisterTransaction.TransactionType direction,
            List<String> tagIds,
            int page,
            int size) {
        // Use default size of 50 if not specified or if size is 0
        if (size <= 0) {
            size = 50;
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by("dateTime").descending());

        List<Criteria> criteria = new ArrayList<>();
        if (date != null) {
            criteria.add(Criteria.where("dateTime")
                    .gte(date.atStartOfDay())
                    .lte(LocalDateTime.of(date, LocalTime.MAX)));
        }
        if (type != null) {
            criteria.add(Criteria.where("registerType").is(type));
        }
        if (direction != null) {
            criteria.add(Criteria.where("type").is(direction));
        }
        List<String> tags = tagIds == null ? List.of()
                : tagIds.stream().filter(id -> id != null && !id.isBlank()).distinct().toList();
        if (!tags.isEmpty()) {
            // Matches transactions whose tag list contains any of the tags.
            criteria.add(Criteria.where("tagIds").in(tags));
        }
        Query query = new Query(criteria.isEmpty() ? new Criteria() : new Criteria().andOperator(criteria));

        long total = mongoTemplate.count(query, CashRegisterTransaction.class);
        List<CashRegisterTransaction> transactions = mongoTemplate.find(query.with(pageable),
                CashRegisterTransaction.class);
        return new PageImpl<>(transactions, pageable, total).map(CashRegisterMapper::toDTO);
    }

}

