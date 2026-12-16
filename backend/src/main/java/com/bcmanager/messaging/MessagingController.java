package com.bcmanager.messaging;

import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.web.PageResponse;
import com.bcmanager.messaging.dto.CampaignRequest;
import com.bcmanager.messaging.dto.CampaignResponse;
import com.bcmanager.messaging.dto.MessageLogResponse;
import com.bcmanager.messaging.dto.MessagingStats;
import com.bcmanager.messaging.dto.MessagingStatus;
import com.bcmanager.messaging.dto.TemplateRequest;
import com.bcmanager.messaging.dto.TemplateResponse;
import com.bcmanager.messaging.dto.TestMessageRequest;
import com.bcmanager.report.ReportFile;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Notification history, dashboard numbers, templates, campaigns and channel status. Every call needs a logged-in admin. */
@RestController
@RequestMapping("/api/messaging")
@Tag(name = "Messaging")
public class MessagingController {

    private final MessagingQueryService query;
    private final TemplateService templates;
    private final CampaignService campaigns;
    private final MessageEnqueueService enqueue;

    public MessagingController(MessagingQueryService query, TemplateService templates, CampaignService campaigns,
                               MessageEnqueueService enqueue) {
        this.query = query;
        this.templates = templates;
        this.campaigns = campaigns;
        this.enqueue = enqueue;
    }

    @GetMapping("/status")
    public MessagingStatus status() {
        return query.status();
    }

    @GetMapping("/stats")
    public MessagingStats stats(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                @RequestParam(required = false) Long groupId, @RequestParam(required = false) Long memberId,
                                @RequestParam(required = false) MessageType type, @RequestParam(required = false) Channel channel) {
        return query.stats(new MessagingQueryService.Filter(from, to, groupId, memberId, type, null, channel, null));
    }

    @GetMapping("/history")
    public PageResponse<MessageLogResponse> history(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long groupId, @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) MessageType type, @RequestParam(required = false) MessageStatus status,
            @RequestParam(required = false) Channel channel, @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int size) {
        return query.history(new MessagingQueryService.Filter(from, to, groupId, memberId, type, status, channel, q), page, size);
    }

    @GetMapping("/history/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long groupId, @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) MessageType type, @RequestParam(required = false) MessageStatus status,
            @RequestParam(required = false) Channel channel, @RequestParam(required = false) String q) {
        ReportFile file = query.export(new MessagingQueryService.Filter(from, to, groupId, memberId, type, status, channel, q));
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.filename()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store").body(file.content());
    }

    @PostMapping("/history/{id}/retry")
    public MessageLogResponse retry(@PathVariable Long id) {
        return query.retry(id);
    }

    @GetMapping("/templates")
    public Map<String, Object> templates() {
        return Map.of("codes", TemplateCodes.ALL, "placeholders", PlaceholderRenderer.ALLOWED.stream().sorted().toList(),
                "templates", templates.list());
    }

    @PutMapping("/templates")
    public TemplateResponse saveTemplate(@Valid @RequestBody TemplateRequest request) {
        return templates.save(request);
    }

    @DeleteMapping("/templates/{code}/{language}")
    public void deleteTemplate(@PathVariable String code, @PathVariable String language) {
        templates.delete(code, language);
    }

    @GetMapping("/campaigns/options")
    public Map<String, Object> campaignOptions() {
        return Map.of("occasions", TemplateCodes.OCCASIONS, "topics", CampaignService.BROADCAST_TOPICS);
    }

    @GetMapping("/campaigns")
    public List<CampaignResponse> campaigns() {
        return campaigns.list();
    }

    @PostMapping("/campaigns")
    public CampaignResponse createCampaign(@Valid @RequestBody CampaignRequest request) {
        return campaigns.create(request);
    }

    @PostMapping("/campaigns/{id}/cancel")
    public CampaignResponse cancelCampaign(@PathVariable Long id) {
        return campaigns.cancel(id);
    }

    /** Queues one test message so the admin can check a provider. It appears in the history like any other message. */
    @PostMapping("/test")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public Map<String, Object> test(@Valid @RequestBody TestMessageRequest request) {
        String to = request.to().trim();
        boolean whatsapp = request.channel() == Channel.WHATSAPP;
        if (whatsapp && !com.bcmanager.common.util.PhoneUtils.isValid(to)) {
            throw new BadRequestException("Enter a 10 digit mobile number.");
        }
        Target target = new Target(null, "Test", whatsapp ? to : null, whatsapp ? null : to, null, null, null, null, null,
                Map.of(), "TEST:" + UUID.randomUUID(), "Test message", "This is a test message from the BC Manager. If you can read it, " + request.channel().name().toLowerCase() + " sending works.");
        EnqueueResult result = enqueue.enqueue(MessageType.TEST, "TEST", List.of(target), EnumSet.of(request.channel()));
        return Map.of("queued", result.queued(), "detail", result.toString());
    }
}
