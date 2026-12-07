package d10.backend.DTO.Data;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Money a set of transactions moved in one day or one month. {@code day} is
 * null when the series is monthly.
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TransactionPeriodTotalDTO {
    private Integer year;
    private Integer month;
    private Integer day;
    private Double inTotal;
    private Double outTotal;
    private Integer count;
}
