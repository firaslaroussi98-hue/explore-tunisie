package tn.exploretunisia.payment.payment.application.port.out;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.payment.payment.domain.Refund;
import tn.exploretunisia.payment.payment.domain.Refund.RefundStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RefundRepository extends JpaRepository<Refund, UUID> {

    List<Refund> findByPaymentIdOrderByRequestedAtDesc(UUID paymentId);

    List<Refund> findByStatusOrderByRequestedAtAsc(RefundStatus status);

    Optional<Refund> findByIdempotencyKey(String idempotencyKey);

    boolean existsByPaymentIdAndStatusIn(UUID paymentId, Collection<RefundStatus> statuses);
}
