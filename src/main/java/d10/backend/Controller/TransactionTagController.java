package d10.backend.Controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import d10.backend.DTO.TransactionTag.CreateTransactionTagDTO;
import d10.backend.DTO.TransactionTag.TransactionTagDTO;
import d10.backend.Service.TransactionTagService;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@RestController
@RequestMapping("/cash-register/tags")
public class TransactionTagController {

    private final TransactionTagService transactionTagService;

    @GetMapping
    public ResponseEntity<List<TransactionTagDTO>> listTags() {
        return ResponseEntity.ok(transactionTagService.findAll());
    }

    @PostMapping
    public ResponseEntity<TransactionTagDTO> createTag(@RequestBody CreateTransactionTagDTO dto) {
        return ResponseEntity.ok(transactionTagService.createTag(dto));
    }

    @PutMapping("/{id}")
    public ResponseEntity<TransactionTagDTO> updateTag(@PathVariable String id,
            @RequestBody CreateTransactionTagDTO dto) {
        return ResponseEntity.ok(transactionTagService.updateTag(id, dto));
    }

    /**
     * Deletes the tag and takes it off every transaction that has it. The
     * sale tag cannot be deleted.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTag(@PathVariable String id) {
        transactionTagService.deleteTag(id);
        return ResponseEntity.noContent().build();
    }

}
