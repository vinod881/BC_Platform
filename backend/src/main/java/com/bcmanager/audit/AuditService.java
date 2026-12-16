package com.bcmanager.audit;

import com.bcmanager.audit.dto.AuditLogResponse;
import com.bcmanager.auth.AdminPrincipal;
import com.bcmanager.auth.CurrentAdmin;
import com.bcmanager.common.web.PageResponse;
import com.bcmanager.common.web.Spec;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Writes and reads the activity log. Entries are added in the same transaction as the change they describe. */
@Service
public class AuditService {

    private static final int MAX_DETAILS = 2000;

    private final AuditLogRepository repository;
    private final ZoneId zone;

    public AuditService(AuditLogRepository repository, @Value("${app.business-zone}") String zone) {
        this.repository = repository;
        this.zone = ZoneId.of(zone);
    }

    /** Logs an action by the signed-in admin (or "system" when there is none, for example a scheduled job). */
    public void log(String action, String entityType, Object entityId, String details) {
        String username = CurrentAdmin.find().map(AdminPrincipal::username).orElse("system");
        logAs(username, action, entityType, entityId, details);
    }

    public void logAs(String username, String action, String entityType, Object entityId, String details) {
        AuditLog entry = new AuditLog();
        entry.setAdminUsername(truncate(username, 40));
        entry.setAction(truncate(action, 60));
        entry.setEntityType(truncate(entityType, 40));
        entry.setEntityId(entityId == null ? null : truncate(String.valueOf(entityId), 40));
        entry.setDetails(details == null ? null : truncate(details, MAX_DETAILS));
        entry.setIpAddress(clientIp());
        repository.save(entry);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(String q, String username, String entityType, LocalDate from,
                                                 LocalDate to, int page, int size) {
        Specification<AuditLog> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (q != null && !q.isBlank()) {
                String text = q.trim();
                ps.add(cb.or(Spec.containsIgnoreCase(cb, root.get("action"), text),
                        Spec.containsIgnoreCase(cb, root.get("details"), text)));
            }
            if (username != null && !username.isBlank()) {
                ps.add(cb.equal(root.get("adminUsername"), username.trim()));
            }
            if (entityType != null && !entityType.isBlank()) {
                ps.add(cb.equal(root.get("entityType"), entityType.trim()));
            }
            if (from != null) {
                ps.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from.atStartOfDay(zone).toInstant()));
            }
            if (to != null) {
                ps.add(cb.lessThan(root.get("createdAt"), to.plusDays(1).atStartOfDay(zone).toInstant()));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Pageable pageable = PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<AuditLog> result = repository.findAll(spec, pageable);
        return PageResponse.of(result, AuditService::toResponse);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> recent(int limit) {
        Pageable pageable = PageResponse.pageable(0, limit, Sort.unsorted());
        return repository.findAllByOrderByCreatedAtDescIdDesc(pageable).stream().map(AuditService::toResponse).toList();
    }

    private static AuditLogResponse toResponse(AuditLog a) {
        return new AuditLogResponse(a.getId(), a.getAdminUsername(), a.getAction(), a.getEntityType(), a.getEntityId(),
                a.getDetails(), a.getIpAddress(), a.getCreatedAt());
    }

    private static String clientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            return truncate(request.getRemoteAddr(), 45);
        }
        return null;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
