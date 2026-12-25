package tn.exploretunisia.booking.booking;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.ParticipantRequest;
import tn.exploretunisia.booking.booking.application.BookingService;
import tn.exploretunisia.booking.booking.domain.BookingDomainException;
import tn.exploretunisia.booking.booking.domain.ParticipantAgeGroup;
import tn.exploretunisia.booking.booking.domain.SoldOutException;
import tn.exploretunisia.booking.schedule.adapter.out.persistence.ActivityScheduleRepository;
import tn.exploretunisia.booking.schedule.domain.ActivitySchedule;

import tn.exploretunisia.testsupport.TestInfrastructure;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the most safety-critical booking rule: capacity can never be oversold, even
 * when every remaining place is requested simultaneously.
 *
 * <p>Requires Docker (Testcontainers). Runs during {@code mvn verify}, not {@code mvn test}.</p>
 */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class BookingConcurrencyIT {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }

    @Autowired
    private BookingService bookingService;

    @Autowired
    private ActivityScheduleRepository schedules;

    @Test
    void onlyOneConcurrentBookingForTheLastPlaceSucceeds() throws Exception {
        Instant now = Instant.now();
        ActivitySchedule schedule = ActivitySchedule.open(UUID.randomUUID(), UUID.randomUUID(), "Boat trip",
                now.plusSeconds(3600), now.plusSeconds(7200), 1, 50000L, "TND", now);
        schedules.saveAndFlush(schedule);

        int contenders = 50;
        ExecutorService pool = Executors.newFixedThreadPool(contenders);
        CountDownLatch ready = new CountDownLatch(contenders);
        CountDownLatch start = new CountDownLatch(1);

        try {
            @SuppressWarnings("unchecked")
            Future<Boolean>[] futures = new Future[contenders];
            for (int i = 0; i < contenders; i++) {
                UUID customerId = UUID.randomUUID();
                futures[i] = pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        bookingService.create(customerId, request(schedule.getId()), null);
                        return true;
                    } catch (SoldOutException expected) {
                        return false;
                    }
                });
            }
            ready.await();
            start.countDown();

            int successes = 0;
            for (Future<Boolean> future : futures) {
                if (future.get()) {
                    successes++;
                }
            }
            assertThat(successes).isEqualTo(1);

            ActivitySchedule reloaded = schedules.findById(schedule.getId()).orElseThrow();
            assertThat(reloaded.getReserved()).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void theSameRequestSentTwentyTimesAtOnceCreatesOneBooking() throws Exception {
        Instant now = Instant.now();
        ActivitySchedule schedule = schedules.saveAndFlush(ActivitySchedule.open(UUID.randomUUID(), UUID.randomUUID(),
                "Boat trip", now.plusSeconds(3600), now.plusSeconds(7200), 30, 50_000L, "TND", now));
        UUID customer = UUID.randomUUID();
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(20)) {
            List<Future<UUID>> results = IntStream.range(0, 20).mapToObj(i -> pool.submit(() -> {
                start.await();
                return bookingService.create(customer, request(schedule.getId()), "same-key").id();
            })).toList();
            start.countDown();

            Set<UUID> bookings = new HashSet<>();
            for (Future<UUID> result : results) {
                bookings.add(result.get());
            }
            assertThat(bookings).hasSize(1);
        }
        assertThat(schedules.findById(schedule.getId()).orElseThrow().getReserved()).isEqualTo(1);

        CreateBookingRequest different = new CreateBookingRequest(schedule.getId(),
                List.of(new ParticipantRequest("Someone Else", ParticipantAgeGroup.ADULT)));
        assertThatThrownBy(() -> bookingService.create(customer, different, "same-key"))
                .isInstanceOfSatisfying(BookingDomainException.class,
                        ex -> assertThat(ex.errorCode()).isEqualTo("IDEMPOTENCY_KEY_REUSED"));
    }

    private CreateBookingRequest request(UUID scheduleId) {
        return new CreateBookingRequest(scheduleId,
                List.of(new ParticipantRequest("Solo Traveller", ParticipantAgeGroup.ADULT)));
    }
}
