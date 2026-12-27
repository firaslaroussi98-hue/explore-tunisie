package tn.exploretunisia.notification.application;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import tn.exploretunisia.notification.domain.Audience;
import tn.exploretunisia.notification.domain.Notification;
import tn.exploretunisia.notification.domain.NotificationChannel;
import tn.exploretunisia.notification.domain.NotificationStatus;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findByRecipientIdAndAudienceAndChannelOrderByCreatedAtDesc(
            UUID recipientId, Audience audience, NotificationChannel channel, Pageable pageable);

    long countByRecipientIdAndAudienceAndChannelAndReadAtIsNull(UUID recipientId, Audience audience,
                                                                NotificationChannel channel);

    Page<Notification> findByChannelAndStatusOrderByCreatedAtDescId(NotificationChannel channel, NotificationStatus status,
                                                                    Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT n FROM Notification n WHERE n.id = :id")
    Optional<Notification> lockById(UUID id);

    /** Locks one email that is due. Two programs never get the same one. */
    @Query(nativeQuery = true, value = """
            SELECT * FROM notification
             WHERE channel = 'EMAIL' AND status IN ('PENDING', 'RETRYING') AND COALESCE(next_retry_at, created_at) <= :now
             ORDER BY COALESCE(next_retry_at, created_at) LIMIT 1 FOR UPDATE SKIP LOCKED
            """)
    Optional<Notification> lockNextEmail(Instant now);

    @Modifying
    @Query("UPDATE Notification n SET n.status = 'SKIPPED', n.failureReason = :reason, n.nextRetryAt = null, n.updatedAt = :now "
            + "WHERE n.recipientId = :user AND n.channel = 'EMAIL' AND n.status IN ('PENDING', 'RETRYING')")
    void skipWaiting(UUID user, String reason, Instant now);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.recipientId = :user")
    void deleteOf(UUID user);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.createdAt < :cutoff")
    int deleteOlderThan(Instant cutoff);
}
