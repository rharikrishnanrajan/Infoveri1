package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.domain.DocumentShare;
import com.legaldms.dmsbackend.repository.DocumentShareRepository;
import com.legaldms.dmsbackend.repository.NotificationRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ShareExpiryNotificationJob {

    private static final Logger log = LoggerFactory.getLogger(ShareExpiryNotificationJob.class);
    private static final String NOTIFICATION_TYPE = "SHARE_EXPIRING";
    private static final Duration WINDOW = Duration.ofHours(24);

    private final DocumentShareRepository shareRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;

    public ShareExpiryNotificationJob(DocumentShareRepository shareRepository,
                                      NotificationRepository notificationRepository,
                                      NotificationService notificationService) {
        this.shareRepository = shareRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelayString = "${app.jobs.share-expiry-interval-ms:3600000}")
    @Transactional
    public void notifyExpiringShares() {
        Instant now = Instant.now();
        List<DocumentShare> expiring = shareRepository.findExpiringBetween(now, now.plus(WINDOW));
        int created = 0;
        for (DocumentShare share : expiring) {
            if (!notificationRepository.existsByUserIdAndTypeAndDocumentId(
                    share.getSharedWith(), NOTIFICATION_TYPE, share.getDocumentId())) {
                notificationService.create(
                        share.getSharedWith(),
                        NOTIFICATION_TYPE,
                        "Your shared access to a document expires within 24 hours",
                        share.getDocumentId());
                created++;
            }
        }
        if (created > 0) {
            log.info("Created {} share-expiry notification(s)", created);
        }
    }
}
