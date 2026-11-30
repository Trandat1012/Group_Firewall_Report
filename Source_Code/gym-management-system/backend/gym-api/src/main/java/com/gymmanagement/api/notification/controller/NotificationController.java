package com.gymmanagement.api.notification.controller;

import com.gymmanagement.api.notification.dto.NotificationResponse;
import com.gymmanagement.api.notification.service.NotificationService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/notifications")
@PreAuthorize("hasAnyRole('MEMBER','TRAINER')")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service) { this.service = service; }

    @GetMapping
    public List<NotificationResponse> mine(Authentication auth) { return service.findMine(accountId(auth)); }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(Authentication auth) {
        return Map.of("count", service.unreadCount(accountId(auth)));
    }

    @PatchMapping("/{notificationId}/read")
    public NotificationResponse markRead(Authentication auth, @PathVariable UUID notificationId) {
        return service.markRead(accountId(auth), notificationId);
    }

    @PatchMapping("/read-all")
    public Map<String, Long> markAllRead(Authentication auth) {
        return Map.of("count", service.markAllRead(accountId(auth)));
    }

    private UUID accountId(Authentication authentication) { return UUID.fromString(authentication.getName()); }
}
