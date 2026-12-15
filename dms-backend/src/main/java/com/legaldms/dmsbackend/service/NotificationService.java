package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.domain.Notification;
import com.legaldms.dmsbackend.repository.NotificationRepository;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public Notification create(UUID userId, String type, String message, UUID documentId) {
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setMessage(message);
        notification.setDocumentId(documentId);
        notification.setCreatedAt(Instant.now());
        return notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public PageResponse<CollaborationDtos.NotificationResponse> listMine(AuthUser actor, Boolean unread, int page,
                                                                       int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        PageRequest pageable = PageRequest.of(safePage, safeSize);
        Page<Notification> notifications;
        if (Boolean.TRUE.equals(unread)) {
            notifications = notificationRepository.findByUserIdAndReadAtIsNullOrderByCreatedAtDesc(actor.id(),
                    pageable);
        } else if (Boolean.FALSE.equals(unread)) {
            notifications = notificationRepository.findByUserIdAndReadAtIsNotNullOrderByCreatedAtDesc(actor.id(),
                    pageable);
        } else {
            notifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(actor.id(), pageable);
        }
        return PageResponse.from(notifications, NotificationService::toResponse);
    }

    @Transactional
    public CollaborationDtos.NotificationResponse markRead(AuthUser actor, UUID notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, actor.id())
                .orElseThrow(() -> ApiException.notFound("Notification not found"));
        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notification = notificationRepository.saveAndFlush(notification);
        }
        return toResponse(notification);
    }

    @Transactional
    public int markAllRead(AuthUser actor) {
        return notificationRepository.markAllRead(actor.id(), Instant.now());
    }

    private static CollaborationDtos.NotificationResponse toResponse(Notification notification) {
        return new CollaborationDtos.NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getMessage(),
                notification.getDocumentId(),
                notification.getReadAt(),
                notification.getCreatedAt());
    }
}
