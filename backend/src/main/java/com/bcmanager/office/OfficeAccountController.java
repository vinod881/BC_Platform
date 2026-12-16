package com.bcmanager.office;

import com.bcmanager.office.OfficeDtos.EntryRequest;
import com.bcmanager.office.OfficeDtos.EntryView;
import com.bcmanager.office.OfficeDtos.PayoutRequest;
import com.bcmanager.office.OfficeDtos.Summary;
import com.bcmanager.office.OfficeDtos.WinnerRow;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/office")
@Tag(name = "Office account")
public class OfficeAccountController {

    private final OfficeAccountService service;

    public OfficeAccountController(OfficeAccountService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    public Summary summary(@RequestParam(required = false) Long groupId,
                           @RequestParam(required = false) Integer year,
                           @RequestParam(required = false) Integer month) {
        return service.summary(groupId, year, month);
    }

    @GetMapping("/collections/{collectionId}/collected")
    public OfficeDtos.Collected collected(@PathVariable Long collectionId) {
        return service.collected(collectionId);
    }

    @GetMapping("/winners")
    public List<WinnerRow> winners(@RequestParam(required = false) Long groupId,
                                   @RequestParam(required = false) Integer year,
                                   @RequestParam(required = false) Integer month) {
        return service.winners(groupId, year, month);
    }

    @PutMapping("/winners/{winnerId}/payout")
    public WinnerRow savePayout(@PathVariable Long winnerId, @Valid @RequestBody PayoutRequest request) {
        return service.savePayout(winnerId, request);
    }

    @DeleteMapping("/winners/{winnerId}/payout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePayout(@PathVariable Long winnerId) {
        service.deletePayout(winnerId);
    }

    @GetMapping("/entries")
    public List<EntryView> entries(@RequestParam(required = false) Integer year,
                                   @RequestParam(required = false) Integer month) {
        return service.entries(year, month);
    }

    @PostMapping("/entries")
    @ResponseStatus(HttpStatus.CREATED)
    public void addEntry(@Valid @RequestBody EntryRequest request) {
        service.addEntry(request);
    }

    @DeleteMapping("/entries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEntry(@PathVariable Long id) {
        service.deleteEntry(id);
    }
}
