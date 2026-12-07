package d10.backend.Mapper;

import d10.backend.DTO.TransactionTag.TransactionTagDTO;
import d10.backend.Model.TransactionTag;

public class TransactionTagMapper {

    private TransactionTagMapper() {
        // Utility class
    }

    public static TransactionTagDTO toDTO(TransactionTag tag) {
        if (tag == null) {
            return null;
        }
        return new TransactionTagDTO(
                tag.getId(),
                tag.getName(),
                TransactionTag.SALE_TAG_ID.equals(tag.getId())
        );
    }

}
