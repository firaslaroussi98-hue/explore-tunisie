package tn.exploretunisia.payment.payment.application.port.out;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.payment.payment.domain.Payment;
import tn.exploretunisia.payment.payment.domain.Payment.PaymentStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByBookingId(UUID bookingId);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findByProviderAndProviderReference(String provider, String providerReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.provider = :provider AND p.providerReference = :providerReference")
    Optional<Payment> lockByProviderAndProviderReference(String provider, String providerReference);

    boolean existsByBookingId(UUID bookingId);

    List<Payment> findByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(PaymentStatus status, Instant now, Limit limit);
}
