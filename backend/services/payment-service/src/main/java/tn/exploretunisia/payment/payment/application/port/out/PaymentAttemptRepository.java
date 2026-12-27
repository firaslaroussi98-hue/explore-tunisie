package tn.exploretunisia.payment.payment.application.port.out;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, UUID> {

    List<PaymentAttempt> findByPaymentIdOrderByCreatedAtDesc(UUID paymentId);

    /** Without loading the attempt, so it is read fresh once the payment is locked. */
    @Query("SELECT a.paymentId FROM PaymentAttempt a WHERE a.id = :id")
    Optional<UUID> findPaymentId(UUID id);

    @Query("SELECT a.id FROM PaymentAttempt a WHERE a.provider = :provider AND a.providerReference = :reference")
    Optional<UUID> findId(String provider, String reference);

    @Query("SELECT a.id FROM PaymentAttempt a WHERE a.provider = :provider AND a.nextCheckAt <= :now ORDER BY a.nextCheckAt")
    List<UUID> findDue(String provider, Instant now, Limit limit);

    /** Attempts nobody can ask about: their company is not set up any more. */
    @Query("SELECT a.id FROM PaymentAttempt a WHERE a.provider <> :provider AND a.status IN (CREATED, REDIRECTED, UNKNOWN) "
            + "AND a.attentionSince IS NULL AND a.expiresAt < :before ORDER BY a.expiresAt")
    List<UUID> findOrphans(String provider, Instant before, Limit limit);

    @Query("SELECT count(a) FROM PaymentAttempt a, Payment p WHERE p.id = a.paymentId AND p.customerId = :customer "
            + "AND (a.nextCheckAt IS NOT NULL OR a.attentionSince IS NOT NULL)")
    int countOpenOf(UUID customer);

    Page<PaymentAttempt> findByAttentionSinceIsNotNullOrderByAttentionSince(Pageable page);
}
