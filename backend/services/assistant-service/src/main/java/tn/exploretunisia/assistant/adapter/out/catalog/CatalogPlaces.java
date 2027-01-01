package tn.exploretunisia.assistant.adapter.out.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.exploretunisia.assistant.application.AssistantProperties;
import tn.exploretunisia.assistant.application.Places;
import tn.exploretunisia.assistant.domain.Place;
import tn.exploretunisia.assistant.domain.Place.Kind;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import java.util.stream.Stream;

/** Reads the public lists like any visitor, every ten minutes. When catalog-service is down the last ones count. */
@Component
class CatalogPlaces implements Places {

    private static final Logger log = LoggerFactory.getLogger(CatalogPlaces.class);
    private static final Duration FRESH = Duration.ofMinutes(10);
    private static final Duration AFTER_A_FAILURE = Duration.ofSeconds(30);

    private final RestClient http;
    private final Clock clock;
    private final AtomicBoolean reading = new AtomicBoolean();
    private volatile Known known = new Known(List.of(), Instant.MIN);

    CatalogPlaces(AssistantProperties properties, Clock clock) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(1_000);
        requests.setReadTimeout(2_000);
        this.http = RestClient.builder().baseUrl(properties.catalogUrl()).requestFactory(requests).build();
        this.clock = clock;
    }

    /** Nobody waits for it: the last list answers while the next one is read. */
    @Override
    public List<Place> all() {
        if (!clock.instant().isBefore(known.until()) && reading.compareAndSet(false, true)) {
            Thread.ofVirtual().name("assistant-places").start(() -> {
                try {
                    refresh();
                } finally {
                    reading.set(false);
                }
            });
        }
        return known.places();
    }

    /** catalog-service may start after this one. */
    @EventListener(ApplicationReadyEvent.class)
    void readFirstList() {
        refresh();
        if (known.places().isEmpty()) {
            Thread.ofVirtual().name("assistant-first-places").start(() -> {
                while (known.places().isEmpty()) {
                    LockSupport.parkNanos(Duration.ofSeconds(5).toNanos());
                    refresh();
                }
            });
        }
    }

    private void refresh() {
        try {
            List<Place> places = Stream.concat(read("/api/v1/regions", Kind.REGION), read("/api/v1/destinations", Kind.DESTINATION)).toList();
            known = new Known(places, clock.instant().plus(FRESH));
        } catch (RestClientException ex) {
            log.warn("The places could not be read: {}", ex.getClass().getSimpleName());
            known = new Known(known.places(), clock.instant().plus(AFTER_A_FAILURE));
        }
    }

    private Stream<Place> read(String path, Kind kind) {
        Named[] found = http.get().uri(path).retrieve().body(Named[].class);
        return found == null ? Stream.empty() : Arrays.stream(found).map(one -> new Place(kind, one.slug(),
                Stream.of(one.nameFr(), one.nameAr(), one.nameEn()).filter(name -> name != null && !name.isBlank())
                        .flatMap(name -> Stream.of(name, beforeAnd(name))).distinct().toList()));
    }

    /** "Tunis et ses environs" is also called "Tunis". */
    private static String beforeAnd(String name) {
        return name.split(" et | and | و", 2)[0].strip();
    }

    private record Named(String slug, String nameFr, String nameAr, String nameEn) {
    }

    private record Known(List<Place> places, Instant until) {
    }
}
