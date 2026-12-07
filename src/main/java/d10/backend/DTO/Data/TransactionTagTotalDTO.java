package d10.backend.DTO.Data;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Money the filtered transactions carrying one tag moved. {@code tagId} is
 * null for the ones with no tag besides those filtered by.
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TransactionTagTotalDTO {
    private String tagId;
    private Double inTotal;
    private Double outTotal;
    private Integer count;
}
