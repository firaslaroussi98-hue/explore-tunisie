package tn.exploretunisia.notification.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.web.PageResponse;
import tn.exploretunisia.notification.adapter.in.web.dto.NotificationResponse;
import tn.exploretunisia.notification.adapter.in.web.dto.UnreadResponse;
import tn.exploretunisia.notification.application.NotificationService;
import tn.exploretunisia.notification.domain.Audience;
import tn.exploretunisia.notification.domain.Notification;

import java.util.UUID;

/** The in-app messages of the person who asks. Someone else's looks missing. */
@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "User notification management")
public class NotificationController {

    private final NotificationService notifications;
    private final CurrentPrincipal principal;

    public NotificationController(NotificationService notifications, CurrentPrincipal principal) {
        this.notifications = notifications;
        this.principal = principal;
    }

    @GetMapping
    @Operation(summary = "List my in-app notifications")
    public PageResponse<NotificationResponse> listMine(@RequestParam(defaultValue = "TRAVELER") Audience audience,
                                                       @RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        Page<Notification> found = notifications.getUserNotifications(principal.userId(), audience,
                PageRequest.of(page, Math.min(size, 100)));
        return PageResponse.of(found.getContent().stream().map(NotificationResponse::from).toList(), found.getNumber(),
                found.getSize(), found.getTotalElements());
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Count my unread in-app notifications")
    public UnreadResponse countUnread(@RequestParam(defaultValue = "TRAVELER") Audience audience) {
        return new UnreadResponse(notifications.countUnread(principal.userId(), audience));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get notification details")
    public NotificationResponse getById(@PathVariable UUID id) {
        return NotificationResponse.from(notifications.getForUser(id, principal.userId()));
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark notification as read")
    public void markAsRead(@PathVariable UUID id) {
        notifications.markAsRead(id, principal.userId());
    }
}
