package d10.backend.DTO.Data;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Cash register transactions matching a filter, folded over its period
 * (GET /data/transactions/summary). Amounts are in the currency of the
 * register filtered by: pesos, or dollars for USD.
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TransactionAnalyticsDTO {
    private Double inTotal;
    private Double outTotal;
    private Integer inCount;
    private Integer outCount;
    /**
     * IN and OUT totals of the same period, register and direction with no tag
     * filter, so a tagged slice can be read as a share of the whole.
     */
    private Double periodInTotal;
    private Double periodOutTotal;
    /** DAY when the period is a month, MONTH otherwise. */
    private String granularity;
    /** Zero filled, oldest first, up to today. */
    private List<TransactionPeriodTotalDTO> periods;
    /** Biggest first; the untagged bucket (tagId null) goes last. */
    private List<TransactionTagTotalDTO> byTag;
}
