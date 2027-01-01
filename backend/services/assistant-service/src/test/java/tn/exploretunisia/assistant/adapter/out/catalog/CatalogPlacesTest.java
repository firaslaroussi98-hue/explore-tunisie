package tn.exploretunisia.assistant.adapter.out.catalog;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import tn.exploretunisia.assistant.application.AssistantProperties;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(30)
class CatalogPlacesTest {

    @Test
    void aCatalogThatStartsLaterIsAskedAgainWithoutWaitingForAVisitor() throws Exception {
        var asked = new AtomicInteger();
        HttpServer catalog = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        catalog.createContext("/", exchange -> {
            boolean down = asked.incrementAndGet() == 1;
            byte[] body = "[{\"slug\":\"douz\",\"nameFr\":\"Douz\"}]".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(down ? 503 : 200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        catalog.start();
        try {
            var places = new CatalogPlaces(new AssistantProperties(true, "", "http://localhost:" + catalog.getAddress().getPort(), 1, 1,
                    Duration.ZERO, Duration.ZERO), Clock.systemUTC());
            places.readFirstList();
            assertThat(places.all()).isEmpty();
            while (asked.get() < 3) {
                Thread.sleep(100);
            }
            Thread.sleep(300);
            assertThat(places.all()).extracting("slug").contains("douz");
        } finally {
            catalog.stop(0);
        }
    }
}
