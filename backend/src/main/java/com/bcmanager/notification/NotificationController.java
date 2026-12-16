package com.bcmanager.notification;

import com.bcmanager.common.web.PageResponse;
import com.bcmanager.notification.dto.NotificationResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public PageResponse<NotificationResponse> list(@RequestParam(required = false) NotificationStatus status,
                                                   @RequestParam(required = false) NotificationKind kind,
                                                   @RequestParam(required = false) Long groupId,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "25") int size) {
        return notificationService.list(status, kind, groupId, page, size);
    }

    @GetMapping("/pending-count")
    public Map<String, Long> pendingCount() {
        return Map.of("count", notificationService.pendingCount());
    }

    @PostMapping("/generate")
    public Map<String, Integer> generate() {
        return Map.of("created", notificationService.generate());
    }

    @PostMapping("/{id}/sent")
    public NotificationResponse markSent(@PathVariable Long id) {
        return notificationService.markSent(id);
    }

    @PostMapping("/{id}/dismiss")
    public NotificationResponse dismiss(@PathVariable Long id) {
        return notificationService.dismiss(id);
    }
}
