package tn.exploretunisia.review.review.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReviewEligibilityTest {

    @Test
    void shouldCreateEligibleFromCompletedBooking() {
        var bookingId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var activityId = UUID.randomUUID();

        var eligibility = ReviewEligibility.eligible(bookingId, userId, activityId);

        assertThat(eligibility.bookingId()).isEqualTo(bookingId);
        assertThat(eligibility.activityId()).isEqualTo(activityId);
        assertThat(eligibility.userId()).isEqualTo(userId);
        assertThat(eligibility.isEligible()).isTrue();
        assertThat(eligibility.reason()).isNull();
    }

    @Test
    void shouldCreateIneligibleWithReason() {
        var bookingId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var reason = "Booking not completed";

        var eligibility = ReviewEligibility.ineligible(bookingId, userId, reason);

        assertThat(eligibility.bookingId()).isEqualTo(bookingId);
        assertThat(eligibility.userId()).isEqualTo(userId);
        assertThat(eligibility.activityId()).isNull();
        assertThat(eligibility.isEligible()).isFalse();
        assertThat(eligibility.reason()).isEqualTo(reason);
    }

    @Test
    void shouldThrowWhenRequireEligibleButNot() {
        var bookingId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var eligibility = ReviewEligibility.ineligible(bookingId, userId, "Not completed");

        assertThatThrownBy(eligibility::requireEligible)
            .isInstanceOf(ReviewDomainException.class)
            .hasMessageContaining("not eligible");
    }

    @Test
    void shouldNotThrowWhenRequireEligibleAndIsEligible() {
        var bookingId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var activityId = UUID.randomUUID();
        var eligibility = ReviewEligibility.eligible(bookingId, userId, activityId);

        eligibility.requireEligible(); // Should not throw
    }
}