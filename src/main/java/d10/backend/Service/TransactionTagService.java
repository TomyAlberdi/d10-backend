package d10.backend.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import d10.backend.DTO.TransactionTag.CreateTransactionTagDTO;
import d10.backend.DTO.TransactionTag.TransactionTagDTO;
import d10.backend.Exception.ExistingAttributeException;
import d10.backend.Exception.ResourceNotFoundException;
import d10.backend.Mapper.TransactionTagMapper;
import d10.backend.Model.CashRegisterTransaction;
import d10.backend.Model.TransactionTag;
import d10.backend.Repository.TransactionTagRepository;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TransactionTagService {

    private static final int MAX_NAME_LENGTH = 40;

    private final TransactionTagRepository tagRepository;
    private final MongoTemplate mongoTemplate;

    /**
     * The tag sales put on their payments, created the first time it is
     * needed so every database gets it without a migration.
     */
    public TransactionTag getOrCreateSaleTag() {
        return tagRepository.findById(TransactionTag.SALE_TAG_ID)
                .orElseGet(() -> tagRepository.save(
                        new TransactionTag(TransactionTag.SALE_TAG_ID, TransactionTag.SALE_TAG_NAME)));
    }

    /** Every tag, sorted by name. */
    public List<TransactionTagDTO> findAll() {
        getOrCreateSaleTag();
        return tagRepository.findAll().stream()
                .sorted(Comparator.comparing(TransactionTag::getName, String.CASE_INSENSITIVE_ORDER))
                .map(TransactionTagMapper::toDTO)
                .toList();
    }

    public TransactionTagDTO createTag(CreateTransactionTagDTO dto) {
        TransactionTag tag = new TransactionTag();
        tag.setName(validateName(dto.getName(), null));
        return TransactionTagMapper.toDTO(tagRepository.save(tag));
    }

    public TransactionTagDTO updateTag(String id, CreateTransactionTagDTO dto) {
        TransactionTag tag = findById(id);
        tag.setName(validateName(dto.getName(), id));
        return TransactionTagMapper.toDTO(tagRepository.save(tag));
    }

    /** Deletes a tag and takes it off every transaction that has it. */
    public void deleteTag(String id) {
        TransactionTag tag = findById(id);
        if (TransactionTag.SALE_TAG_ID.equals(id)) {
            throw new IllegalArgumentException(
                    "La etiqueta \"" + tag.getName() + "\" se asigna a las ventas y no se puede eliminar.");
        }
        mongoTemplate.updateMulti(
                Query.query(Criteria.where("tagIds").is(id)),
                new Update().pull("tagIds", id),
                CashRegisterTransaction.class);
        tagRepository.deleteById(id);
    }

    /**
     * The tags to store on a transaction: each id once, in the order given.
     * Fails if one does not exist, so a transaction never points to a
     * missing tag.
     */
    public List<String> resolveTagIds(List<String> tagIds) {
        Set<String> unique = new LinkedHashSet<>();
        if (tagIds != null) {
            for (String id : tagIds) {
                if (id != null && !id.isBlank()) {
                    unique.add(id);
                }
            }
        }
        if (unique.isEmpty()) {
            return new ArrayList<>();
        }
        Set<String> existing = new HashSet<>();
        tagRepository.findAllById(unique).forEach(tag -> existing.add(tag.getId()));
        for (String id : unique) {
            if (!existing.contains(id)) {
                throw new IllegalArgumentException("La etiqueta con ID " + id + " no existe.");
            }
        }
        return new ArrayList<>(unique);
    }

    private TransactionTag findById(String id) {
        return tagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Etiqueta con ID " + id + " no encontrada."));
    }

    /**
     * Trims the name and checks it is not empty, too long or already used by
     * another tag, ignoring case. {@code id} is the tag being renamed, null
     * for a new one.
     */
    private String validateName(String rawName, String id) {
        String name = rawName == null ? "" : rawName.trim().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            throw new IllegalArgumentException("El nombre de la etiqueta es obligatorio.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "El nombre de la etiqueta puede tener hasta " + MAX_NAME_LENGTH + " caracteres.");
        }
        // So a new tag cannot take the sale tag's name before it exists.
        getOrCreateSaleTag();
        boolean taken = tagRepository.findAll().stream()
                .anyMatch(tag -> !tag.getId().equals(id) && name.equalsIgnoreCase(tag.getName()));
        if (taken) {
            throw new ExistingAttributeException("Ya existe una etiqueta llamada \"" + name + "\".");
        }
        return name;
    }

}
