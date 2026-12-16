package com.bcmanager.winner;

import com.bcmanager.winner.dto.EligibleMember;
import com.bcmanager.winner.dto.WinnerRequest;
import com.bcmanager.winner.dto.WinnerResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Winners")
public class WinnerController {

    private final WinnerService winnerService;

    public WinnerController(WinnerService winnerService) {
        this.winnerService = winnerService;
    }

    @GetMapping("/groups/{groupId}/winners")
    public List<WinnerResponse> list(@PathVariable Long groupId) {
        return winnerService.listForGroup(groupId);
    }

    @GetMapping("/collections/{collectionId}/winner/eligible")
    public List<EligibleMember> eligible(@PathVariable Long collectionId) {
        return winnerService.eligible(collectionId);
    }

    @PostMapping("/collections/{collectionId}/winner")
    @ResponseStatus(HttpStatus.CREATED)
    public WinnerResponse select(@PathVariable Long collectionId, @Valid @RequestBody WinnerRequest request) {
        return winnerService.select(collectionId, request);
    }

    @PutMapping("/collections/{collectionId}/winner")
    public WinnerResponse update(@PathVariable Long collectionId, @Valid @RequestBody WinnerRequest request) {
        return winnerService.update(collectionId, request);
    }

    @DeleteMapping("/collections/{collectionId}/winner")
    public ResponseEntity<Void> remove(@PathVariable Long collectionId) {
        winnerService.remove(collectionId);
        return ResponseEntity.noContent().build();
    }
}
