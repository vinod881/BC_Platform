package com.bcmanager.messaging;

import com.bcmanager.messaging.WhatsAppComposeService.Composed;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/messaging")
@Tag(name = "WhatsApp message text")
public class WhatsAppComposeController {

    public record ComposeRequest(@NotNull Long paymentId, @NotNull WhatsAppComposeService.Kind kind) {
    }

    private final WhatsAppComposeService service;

    public WhatsAppComposeController(WhatsAppComposeService service) {
        this.service = service;
    }

    /** The text for one member's WhatsApp button; the browser opens WhatsApp with it. */
    @PostMapping("/whatsapp-compose")
    public Composed compose(@Valid @RequestBody ComposeRequest request) {
        return service.compose(request.paymentId(), request.kind());
    }
}
