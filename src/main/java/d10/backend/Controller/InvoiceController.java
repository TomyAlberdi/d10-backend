package d10.backend.Controller;

import java.time.LocalDate;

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

import d10.backend.DTO.Invoice.CreateInvoiceDTO;
import d10.backend.Model.Invoice;
import d10.backend.Service.InvoiceService;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@RestController
@RequestMapping("/invoice")
public class InvoiceController {

    private final InvoiceService invoiceService;

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable String id) {
        return ResponseEntity.ok(invoiceService.findById(id));
    }

    @PostMapping
    public ResponseEntity<?> save(
            @RequestBody CreateInvoiceDTO createInvoiceDTO,
            @RequestParam(value = "allowNegativeStock", defaultValue = "false") boolean allowNegativeStock) {
        return ResponseEntity.ok(invoiceService.createInvoice(createInvoiceDTO, allowNegativeStock));
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(
            @PathVariable String id,
            @RequestBody CreateInvoiceDTO createInvoiceDTO,
            @RequestParam(value = "allowNegativeStock", defaultValue = "false") boolean allowNegativeStock) {
        return ResponseEntity.ok(invoiceService.updateInvoice(id, createInvoiceDTO, allowNegativeStock));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable String id) {
        invoiceService.deleteInvoice(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/search")
    public ResponseEntity<?> search(
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "status", required = false) Invoice.Status status,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "stockNotDecreased", defaultValue = "false") boolean stockNotDecreased) {
        return ResponseEntity.ok(invoiceService.searchInvoices(q, status, from, to, stockNotDecreased));
    }

    @GetMapping("/stock-not-decreased")
    public ResponseEntity<?> getInvoicesWithStockNotDecreased() {
        return ResponseEntity.ok(invoiceService.getInvoicesWithStockNotDecreased());
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable String id,
            @RequestParam(name = "status", required = true) Invoice.Status status,
            @RequestParam(value = "allowNegativeStock", defaultValue = "false") boolean allowNegativeStock) {
        return ResponseEntity.ok(invoiceService.updateInvoiceStatus(id, status, allowNegativeStock));
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<?> getInvoicesByProductId(@PathVariable String productId) {
        return ResponseEntity.ok(invoiceService.findInvoicesByProductId(productId));
    }

}
