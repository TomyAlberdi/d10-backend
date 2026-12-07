package d10.backend.Model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A label the user puts on cash register transactions to group them. A
 * transaction holds the ids of its tags, so renaming a tag renames it
 * everywhere.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "transaction_tags")
public class TransactionTag {

    /** The tag every payment of a sale gets. It cannot be deleted. */
    public static final String SALE_TAG_ID = "SALE_TAG";
    public static final String SALE_TAG_NAME = "Venta";

    @Id
    private String id;

    private String name;

}
