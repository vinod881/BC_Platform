package com.bcmanager.messaging;

import com.bcmanager.messaging.dto.ManualWhatsAppItem;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/messaging/whatsapp-queue")
@Tag(name = "WhatsApp to send")
public class ManualWhatsAppController {

    private final ManualWhatsAppService service;

    public ManualWhatsAppController(ManualWhatsAppService service) {
        this.service = service;
    }

    @GetMapping
    public List<ManualWhatsAppItem> waiting() {
        return service.waiting();
    }

    @PostMapping("/{id}/sent")
    public ResponseEntity<Void> sent(@PathVariable Long id) {
        service.markSent(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/skip")
    public ResponseEntity<Void> skip(@PathVariable Long id) {
        service.skip(id);
        return ResponseEntity.noContent().build();
    }
}
