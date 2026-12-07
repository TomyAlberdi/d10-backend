package d10.backend.DTO.TransactionTag;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TransactionTagDTO {

    private String id;

    private String name;

    /** Whether this is the sale tag, which cannot be deleted. */
    private boolean system;

}
