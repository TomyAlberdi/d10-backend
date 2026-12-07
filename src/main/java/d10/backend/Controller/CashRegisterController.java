package d10.backend.Controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import d10.backend.DTO.CashRegister.CashRegisterDTO;
import d10.backend.DTO.CashRegister.CashRegisterDailyTotalsDTO;
import d10.backend.DTO.CashRegister.CashRegisterTransactionDTO;
import d10.backend.DTO.CashRegister.CreateCashRegisterTransactionDTO;
import d10.backend.Model.CashRegister;
import d10.backend.Model.CashRegisterTransaction;
import d10.backend.Service.CashRegisterService;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@RestController
@RequestMapping("/cash-register")
public class CashRegisterController {

    private final CashRegisterService cashRegisterService;

    @GetMapping
    public ResponseEntity<CashRegisterDTO> getCurrentAmount(@RequestParam("type") CashRegister.CashRegisterType type) {
        return ResponseEntity.ok(cashRegisterService.getCurrentAmount(type));
    }

    @PostMapping("/transactions")
    public ResponseEntity<CashRegisterTransactionDTO> createTransaction(
            @RequestBody CreateCashRegisterTransactionDTO dto) {
        return ResponseEntity.ok(cashRegisterService.createTransaction(dto));
    }

    @PutMapping("/transactions/{id}")
    public ResponseEntity<CashRegisterTransactionDTO> updateTransaction(
            @PathVariable String id,
            @RequestBody CreateCashRegisterTransactionDTO dto) {
        return ResponseEntity.ok(cashRegisterService.updateTransaction(id, dto));
    }

    @DeleteMapping("/transactions/{id}")
    public ResponseEntity<Void> deleteTransaction(@PathVariable String id) {
        cashRegisterService.deleteTransaction(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Transactions linked to a sale, oldest first.
     */
    @GetMapping("/transactions/invoice/{invoiceId}")
    public ResponseEntity<List<CashRegisterTransactionDTO>> listTransactionsByInvoice(@PathVariable String invoiceId) {
        return ResponseEntity.ok(cashRegisterService.findByInvoiceId(invoiceId));
    }

    @GetMapping("/transactions")
    public ResponseEntity<List<CashRegisterTransactionDTO>> listTransactionsByDate(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(value = "type", required = false) CashRegister.CashRegisterType type) {
        return ResponseEntity.ok(cashRegisterService.listTransactionsByDate(date, type));
    }

    /**
     * Returns paginated transactions.
     * Default page size: 50
     * If date is provided, filters by that date. If not provided, returns all transactions.
     * Supports optional type filter (PAPER, DIGITAL or USD), optional direction filter (IN or OUT)
     * and optional tag filter (tag ids, repeated as tag=a&tag=b; a transaction matches if it has any).
     */
    @GetMapping("/transactions/paginated")
    public ResponseEntity<Page<CashRegisterTransactionDTO>> listTransactionsPaginated(
            @RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(value = "type", required = false) CashRegister.CashRegisterType type,
            @RequestParam(value = "direction", required = false) CashRegisterTransaction.TransactionType direction,
            @RequestParam(value = "tag", required = false) List<String> tags,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "50") int size) {
        return ResponseEntity.ok(cashRegisterService.listTransactionsPaginated(date, type, direction, tags, page, size));
    }

    /**
     * Returns the aggregated IN/OUT totals for a given day (and optional register type).
     */
    @GetMapping("/transactions/summary")
    public ResponseEntity<CashRegisterDailyTotalsDTO> getDailyTotals(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(value = "type", required = false) CashRegister.CashRegisterType type) {
        return ResponseEntity.ok(cashRegisterService.getDailyTotals(date, type));
    }

}

