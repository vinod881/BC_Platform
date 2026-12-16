package com.bcmanager.collection;

import com.bcmanager.collection.dto.CollectionResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Monthly collections")
public class CollectionController {

    private final CollectionService collectionService;

    public CollectionController(CollectionService collectionService) {
        this.collectionService = collectionService;
    }

    @GetMapping("/groups/{groupId}/collections")
    public List<CollectionResponse> list(@PathVariable Long groupId) {
        return collectionService.listForGroup(groupId);
    }

    @PostMapping("/groups/{groupId}/collections/generate-next")
    @ResponseStatus(HttpStatus.CREATED)
    public CollectionResponse generateNext(@PathVariable Long groupId) {
        return collectionService.generateNext(groupId);
    }

    @GetMapping("/collections/{id}")
    public CollectionResponse get(@PathVariable Long id) {
        return collectionService.get(id);
    }

    @PostMapping("/collections/{id}/lock")
    public CollectionResponse lock(@PathVariable Long id) {
        return collectionService.lock(id);
    }

    @PostMapping("/collections/{id}/unlock")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public CollectionResponse unlock(@PathVariable Long id) {
        return collectionService.unlock(id);
    }
}
