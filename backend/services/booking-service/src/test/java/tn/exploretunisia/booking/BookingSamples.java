package tn.exploretunisia.booking;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.jdbc.core.simple.JdbcClient;
import tn.exploretunisia.booking.activity.application.ActivityDirectory;
import tn.exploretunisia.booking.activity.domain.ActivityCopy;
import tn.exploretunisia.booking.activity.domain.PickupPlace;
import tn.exploretunisia.booking.booking.adapter.in.web.dto.CreateBookingRequest;
import tn.exploretunisia.booking.schedule.adapter.in.web.dto.CreateScheduleRequest;
import tn.exploretunisia.booking.schedule.application.ScheduleService;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/** One published activity of one provider: 10 people at most, 50 dinars, two hours. */
@TestComponent
public class BookingSamples {

    public static final long PRICE = 50_000;
    public static final PickupPlace DOUZ = new PickupPlace("Douz", 30);

    private final ActivityDirectory directory;
    private final ScheduleService sessions;
    private final JdbcClient jdbc;
    private final JsonMapper json;

    BookingSamples(ActivityDirectory directory, ScheduleService sessions, JdbcClient jdbc, JsonMapper json) {
        this.directory = directory;
        this.sessions = sessions;
        this.jdbc = jdbc;
        this.json = json;
    }

    public void activity(UUID activity, UUID provider, String status, long price, long version) {
        activity(activity, provider, status, price, version, 10, "FLEXIBLE");
    }

    public void activity(UUID activity, UUID provider, String status, long price, long version, int largestGroup, String policy) {
        directory.activityChanged(UUID.randomUUID(), version, new ActivityCopy(activity, provider, status, "Kayak", 120, 1,
                largestGroup, price, "TND", policy, false, 0, null, List.of()));
    }

    /** Two nights in the desert, to be booked ten days before, with pickup in Douz. */
    public void trip(UUID activity, UUID provider, long version, boolean licensed) {
        directory.providerChanged(UUID.randomUUID(), version, provider, "ACTIVE", licensed);
        directory.activityChanged(UUID.randomUUID(), version, new ActivityCopy(activity, provider, "PUBLISHED", "Sahara", 57 * 60, 1, 10,
                PRICE, "TND", "TRIP", false, 2, 240, List.of(DOUZ)));
    }

    public void offersPickup(UUID session, long version, PickupPlace... places) {
        directory.activityChanged(UUID.randomUUID(), version, new ActivityCopy(activityOf(session), providerOf(session), "PUBLISHED", "Kayak",
                120, 1, 10, PRICE, "TND", "FLEXIBLE", false, 0, null, List.of(places)));
    }

    public UUID session(UUID activity, UUID provider, int places) {
        return session(activity, provider, places, 3);
    }

    public UUID session(UUID activity, UUID provider, int places, int inDays) {
        return sessions.create(provider, activity, new CreateScheduleRequest(inDays(inDays), places, null, 0)).getFirst().id();
    }

    /** A new published activity with one session in three days. */
    public UUID session(int places) {
        UUID activity = UUID.randomUUID(), provider = UUID.randomUUID();
        activity(activity, provider, "PUBLISHED", PRICE, 1);
        return session(activity, provider, places);
    }

    public static LocalDateTime inDays(int days) {
        return LocalDateTime.now(ScheduleService.TUNISIA).plusDays(days).truncatedTo(ChronoUnit.MINUTES);
    }

    public static CreateBookingRequest people(UUID session, int people) {
        return new CreateBookingRequest(session, people, 0, "Amel Test", "+216 20 000 000", people * PRICE, "FLEXIBLE", null, "ar", null, null);
    }

    public static String key() {
        return UUID.randomUUID().toString();
    }

    public UUID providerOf(UUID session) {
        return jdbc.sql("SELECT provider_id FROM activity_schedule WHERE id = ?").param(session).query(UUID.class).single();
    }

    public UUID activityOf(UUID session) {
        return jdbc.sql("SELECT activity_id FROM activity_schedule WHERE id = ?").param(session).query(UUID.class).single();
    }

    public int reserved(UUID session) {
        return jdbc.sql("SELECT reserved FROM activity_schedule WHERE id = ?").param(session).query(Integer.class).single();
    }

    public void holdEnded(UUID booking) {
        jdbc.sql("UPDATE booking SET hold_expires_at = now() - interval '1 second' WHERE id = ?").param(booking).update();
    }

    /** The start of the session and of its bookings, as if the time had passed. It lasts two hours. */
    public void startsIn(UUID session, Duration left) {
        jdbc.sql("""
                UPDATE activity_schedule SET start_at = now() + make_interval(secs => :left), end_at = now() + make_interval(secs => :left + 7200),
                       booking_closes_at = now() + make_interval(secs => :left - 43200) WHERE id = :id""")
                .param("left", left.toSeconds()).param("id", session).update();
        jdbc.sql("UPDATE booking SET session_start_at = s.start_at, session_end_at = s.end_at FROM activity_schedule s WHERE s.id = schedule_id AND s.id = ?")
                .param(session).update();
    }

    public void sessionEnded(UUID session, int hoursAgo) {
        jdbc.sql("""
                UPDATE activity_schedule SET start_at = now() - make_interval(hours => :ago + 2), end_at = now() - make_interval(hours => :ago),
                       booking_closes_at = now() - make_interval(hours => :ago + 14) WHERE id = :id""")
                .param("ago", hoursAgo).param("id", session).update();
        jdbc.sql("UPDATE booking SET session_start_at = s.start_at, session_end_at = s.end_at FROM activity_schedule s WHERE s.id = schedule_id AND s.id = ?")
                .param(session).update();
    }

    public List<JsonNode> events(String topic, UUID id) {
        return jdbc.sql("SELECT payload FROM outbox_event WHERE topic = ? AND aggregate_id = ? ORDER BY sequence")
                .params(topic, id.toString()).query(String.class).list().stream().map(json::readTree).toList();
    }

    public List<String> bookingEvents(UUID booking) {
        return events("booking.booking.v1", booking).stream().map(event -> event.get("eventType").asString()).toList();
    }
}
