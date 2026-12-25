package tn.exploretunisia.payment.payment.application.port.out;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import tn.exploretunisia.payment.payment.domain.PaymentAttempt;

import java.util.List;
import java.util.UUID;

@Repository
public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, UUID> {

    List<PaymentAttempt> findByPaymentIdOrderByCreatedAtDesc(UUID paymentId);
}
