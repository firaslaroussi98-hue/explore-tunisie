package tn.exploretunisia.notification.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.notification.adapter.in.web.dto.NotificationResponse;
import tn.exploretunisia.notification.adapter.in.web.dto.NotificationSummaryResponse;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;

import java.util.List;
import java.util.UUID;

/**
 * User-facing notification endpoints (in-app notifications).
 */
@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "User notification management")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "List my in-app notifications")
    public ResponseEntity<PageResponse<NotificationSummaryResponse>> listMine(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        UUID userId = UUID.fromString(jwt.getSubject());
        Pageable pageable = PageRequest.of(page, Math.min(size, 100));

        Page<Notification> notifications = notificationService.getUserNotifications(userId, pageable);

        // Filter to only IN_APP notifications
        List<NotificationSummaryResponse> inAppNotifications = notifications.getContent().stream()
                .filter(n -> n.getChannel() == NotificationChannel.IN_APP)
                .map(NotificationSummaryResponse::from)
                .toList();

        return ResponseEntity.ok(PageResponse.of(
                inAppNotifications,
                notifications.getNumber(),
                notifications.getSize(),
                notifications.getTotalElements()
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get notification details")
    public ResponseEntity<NotificationResponse> getById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        UUID userId = UUID.fromString(jwt.getSubject());

        Page<Notification> page = notificationService.getUserNotifications(userId, PageRequest.of(0, 1000));
        Notification notification = page.getContent().stream()
                .filter(n -> n.getId().equals(id))
                .findFirst()
                .orElse(null);

        if (notification == null || !notification.isOwnedBy(userId)) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(NotificationResponse.from(notification));
    }

    @PostMapping("/{id}/read")
    @Operation(summary = "Mark notification as read")
    public ResponseEntity<Void> markAsRead(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id) {
        UUID userId = UUID.fromString(jwt.getSubject());
        notificationService.markAsRead(id, userId);
        return ResponseEntity.noContent().build();
    }
}
