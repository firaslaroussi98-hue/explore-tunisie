package tn.exploretunisia.payment.payment.application.port.out;

import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.payment.payment.domain.Refund;
import tn.exploretunisia.payment.payment.domain.Refund.RefundStatus;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RefundRepository extends JpaRepository<Refund, UUID> {

    List<Refund> findByPaymentIdOrderByRequestedAtDesc(UUID paymentId);

    boolean existsByAttemptId(UUID attemptId);

    Page<Refund> findByStatusInOrderByRequestedAt(Collection<RefundStatus> statuses, Pageable page);

    @Query("SELECT count(r) FROM Refund r, Payment p WHERE p.id = r.paymentId AND p.customerId = :customer AND r.status <> COMPLETED")
    int countOpenOf(UUID customer);

    @Query("SELECT r.paymentId FROM Refund r WHERE r.id = :id")
    Optional<UUID> findPaymentId(UUID id);

    @Query("SELECT r.id FROM Refund r WHERE r.status = :status AND r.updatedAt <= :before ORDER BY r.requestedAt")
    List<UUID> findIds(RefundStatus status, Instant before, Limit limit);
}
