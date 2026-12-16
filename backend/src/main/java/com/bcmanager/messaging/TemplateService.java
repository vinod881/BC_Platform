package com.bcmanager.messaging;

import com.bcmanager.audit.AuditService;
import com.bcmanager.auth.CurrentAdmin;
import com.bcmanager.auth.AdminPrincipal;
import com.bcmanager.common.exception.BadRequestException;
import com.bcmanager.common.exception.ResourceNotFoundException;
import com.bcmanager.messaging.dto.TemplateRequest;
import com.bcmanager.messaging.dto.TemplateResponse;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Stores the editable message texts and renders them for a language, falling back to the default language. */
@Service
public class TemplateService {

    public record Rendered(String subject, String body) {
    }

    private final MessageTemplateRepository repository;
    private final MessagingSettings settings;
    private final AuditService audit;

    public TemplateService(MessageTemplateRepository repository, MessagingSettings settings, AuditService audit) {
        this.repository = repository;
        this.settings = settings;
        this.audit = audit;
    }

    /** Picks the template in the member's language, then the default language, then English. */
    @Transactional(readOnly = true)
    public Rendered render(String code, String language, Map<String, String> values) {
        MessageTemplate t = find(code, language);
        return new Rendered(PlaceholderRenderer.render(t.getSubject(), values), PlaceholderRenderer.render(t.getBody(), values));
    }

    /** The language that was actually used for the code, so the history shows what the person received. */
    @Transactional(readOnly = true)
    public String resolveLanguage(String code, String language) {
        return find(code, language).getLanguage();
    }

    public record Resolved(String subject, String body, String language) {
    }

    /** The raw template (placeholders not yet replaced). Callers that render for many people look it up once. */
    @Transactional(readOnly = true)
    public Resolved resolve(String code, String language) {
        MessageTemplate t = find(code, language);
        return new Resolved(t.getSubject(), t.getBody(), t.getLanguage());
    }

    private MessageTemplate find(String code, String language) {
        for (String lang : new String[]{language, settings.defaultLanguage(), "EN"}) {
            if (lang == null) {
                continue;
            }
            var found = repository.findByCodeAndLanguage(code, lang.toUpperCase(java.util.Locale.ENGLISH));
            if (found.isPresent()) {
                return found.get();
            }
        }
        throw new ResourceNotFoundException("Message template " + code, 0L);
    }

    @Transactional(readOnly = true)
    public List<TemplateResponse> list() {
        return repository.findAllByOrderByCodeAscLanguageAsc().stream().map(TemplateService::toResponse).toList();
    }

    @Transactional
    public TemplateResponse save(TemplateRequest request) {
        String code = request.code().trim().toUpperCase(java.util.Locale.ENGLISH);
        String language = request.language().trim().toUpperCase(java.util.Locale.ENGLISH);
        if (!TemplateCodes.ALL.containsKey(code)) {
            throw new BadRequestException("Unknown template '" + code + "'.");
        }
        Set<String> unknown = new java.util.LinkedHashSet<>(PlaceholderRenderer.unknown(request.subject()));
        unknown.addAll(PlaceholderRenderer.unknown(request.body()));
        if (!unknown.isEmpty()) {
            throw new BadRequestException("Unknown placeholder " + String.join(", ", unknown.stream().map(u -> "{" + u + "}").toList())
                    + ". Allowed: " + String.join(", ", PlaceholderRenderer.ALLOWED.stream().sorted().map(u -> "{" + u + "}").toList()) + ".");
        }
        MessageTemplate t = repository.findByCodeAndLanguage(code, language).orElseGet(() -> {
            MessageTemplate n = new MessageTemplate();
            n.setCode(code);
            n.setLanguage(language);
            return n;
        });
        t.setSubject(request.subject().trim());
        t.setBody(request.body().replace("\r\n", "\n").strip());
        t.setUpdatedAt(Instant.now());
        t.setUpdatedBy(CurrentAdmin.find().map(AdminPrincipal::username).orElse("system"));
        MessageTemplate saved = repository.save(t);
        audit.log("TEMPLATE_UPDATED", "MessageTemplate", saved.getId(), code + " " + language);
        return toResponse(saved);
    }

    @Transactional
    public void delete(String code, String language) {
        if ("EN".equalsIgnoreCase(language)) {
            throw new BadRequestException("The English template is the fallback for every language and cannot be deleted.");
        }
        MessageTemplate t = repository.findByCodeAndLanguage(code.toUpperCase(java.util.Locale.ENGLISH), language.toUpperCase(java.util.Locale.ENGLISH))
                .orElseThrow(() -> new ResourceNotFoundException("Message template", 0L));
        repository.delete(t);
        audit.log("TEMPLATE_DELETED", "MessageTemplate", t.getId(), code + " " + language);
    }

    private static TemplateResponse toResponse(MessageTemplate t) {
        return new TemplateResponse(t.getId(), t.getCode(), TemplateCodes.ALL.getOrDefault(t.getCode(), t.getCode()),
                t.getLanguage(), t.getSubject(), t.getBody(), t.getUpdatedBy(), t.getUpdatedAt());
    }
}
