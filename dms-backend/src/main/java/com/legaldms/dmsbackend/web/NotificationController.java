package com.legaldms.dmsbackend.web;

import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.service.NotificationService;
import com.legaldms.dmsbackend.web.dto.AuthDtos;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public PageResponse<CollaborationDtos.NotificationResponse> list(
            @AuthenticationPrincipal AuthUser actor,
            @RequestParam(required = false) Boolean unread,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return notificationService.listMine(actor, unread, page, size);
    }

    @RequestMapping(value = "/{notificationId}/read", method = {RequestMethod.POST, RequestMethod.PUT})
    @PreAuthorize("isAuthenticated()")
    public CollaborationDtos.NotificationResponse markRead(@AuthenticationPrincipal AuthUser actor,
                                                           @PathVariable UUID notificationId) {
        return notificationService.markRead(actor, notificationId);
    }

    @PostMapping("/read-all")
    @PreAuthorize("isAuthenticated()")
    public AuthDtos.MessageResponse markAllRead(@AuthenticationPrincipal AuthUser actor) {
        int updated = notificationService.markAllRead(actor);
        return new AuthDtos.MessageResponse("Marked " + updated + " notification(s) as read");
    }
}
