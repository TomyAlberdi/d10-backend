package d10.backend.DTO.Data;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The monthly ticket and m2 metrics folded over one period: a whole year (year
 * to date when it is the current one), a single month of it, or all time.
 * Ratios are recomputed from the summed figures, never averaged month over
 * month, so a quiet month weighs what it sold.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SalesMetricsSummaryDTO {
    /** Null for an all time summary. */
    private Integer year;
    /** 1-12 for a single month summary, null otherwise. */
    private Integer month;
    private Integer invoiceCount;
    private Double revenue;
    private Double avgTicket;
    private Integer m2InvoiceCount;
    private Double surfaceM2;
    private Double m2Revenue;
    private Double avgTicketM2;
    private Double avgPricePerM2;
}
