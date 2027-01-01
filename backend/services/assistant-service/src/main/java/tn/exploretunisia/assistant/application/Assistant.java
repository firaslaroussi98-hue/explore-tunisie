package tn.exploretunisia.assistant.application;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import tn.exploretunisia.assistant.domain.Answer;
import tn.exploretunisia.assistant.domain.Search;
import tn.exploretunisia.assistant.domain.Sorted;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/** Turns a message into a search or into one of our answers. The message is never stored, logged or counted by its words. */
@Service
public class Assistant {

    private static final ZoneId TUNISIA = ZoneId.of("Africa/Tunis");

    private final LanguageModel model;
    private final Places places;
    private final AssistantProperties properties;
    private final MeterRegistry meters;
    private final Clock clock;
    private final Semaphore admitted;
    private final Semaphore working;

    public Assistant(LanguageModel model, Places places, AssistantProperties properties, MeterRegistry meters, Clock clock) {
        this.model = model;
        this.places = places;
        this.properties = properties;
        this.meters = meters;
        this.clock = clock;
        this.admitted = new Semaphore(properties.atOnce() + properties.waiting());
        this.working = new Semaphore(properties.atOnce(), true);
    }

    public Reply reply(String message) {
        if (!properties.enabled()) {
            throw new AssistantUnavailableException("ASSISTANT_OFF", "The assistant is switched off");
        }
        long start = System.nanoTime();
        try {
            Reply reply = understand(plain(message));
            count(reply.search() != null ? "search" : reply.answer() != null ? reply.answer().name().toLowerCase(Locale.ROOT) : "unknown", start);
            return reply;
        } catch (AssistantUnavailableException ex) {
            count(ex.code().equals("ASSISTANT_BUSY") ? "busy" : "failed", start);
            throw ex;
        }
    }

    private Reply understand(String message) {
        Sorted sorted = inTurn(message);
        if ("search".equals(sorted.topic())) {
            return new Reply(null, Search.from(sorted, message, places.all(), LocalDate.now(clock.withZone(TUNISIA))).orElse(null));
        }
        return new Reply(Answer.of(sorted.topic()).orElse(null), null);
    }

    private Sorted inTurn(String message) {
        if (!admitted.tryAcquire()) {
            throw busy();
        }
        try {
            if (!working.tryAcquire(properties.maxWait().toMillis(), TimeUnit.MILLISECONDS)) {
                throw busy();
            }
            try {
                return model.sort(message);
            } finally {
                working.release();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw busy();
        } finally {
            admitted.release();
        }
    }

    /** Without the signs that the model uses for itself: with them a message could pretend to be our instructions. */
    private static String plain(String message) {
        return message.replaceAll("[<>|\\[\\]{}\\p{Cntrl}\\p{Cf}]+", " ").strip();
    }

    private static AssistantUnavailableException busy() {
        return new AssistantUnavailableException("ASSISTANT_BUSY", "Too many messages at the same time");
    }

    private void count(String outcome, long start) {
        meters.timer("etx.assistant.messages", "outcome", outcome).record(Duration.ofNanos(System.nanoTime() - start));
    }
}
