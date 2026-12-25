package tn.exploretunisia.notification.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findByRecipientIdAndChannelOrderByCreatedAtDesc(UUID recipientId, NotificationChannel channel,
                                                                       Pageable pageable);

    @Query("SELECT n FROM Notification n WHERE n.status IN :statuses AND (n.nextRetryAt IS NULL OR n.nextRetryAt <= :now) ORDER BY n.createdAt ASC")
    List<Notification> findRetriableNotifications(List<NotificationStatus> statuses, Instant now, Pageable pageable);

    @Query("SELECT n FROM Notification n WHERE n.createdAt < :cutoff")
    List<Notification> findOldNotifications(Instant cutoff, Pageable pageable);
}
