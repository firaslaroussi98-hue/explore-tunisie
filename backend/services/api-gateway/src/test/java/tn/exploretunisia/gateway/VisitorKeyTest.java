package tn.exploretunisia.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class VisitorKeyTest {

    /** The visitor sends another one each time. It must change nothing. */
    private static final AtomicInteger INVENTED = new AtomicInteger();

    private final VisitorKey keys = new VisitorKey();

    @Test
    void everyAddressHasANumberThatDoesNotShowIt() {
        assertThat(keys.of(from("41.224.1.1"))).isEqualTo(keys.of(from("41.224.1.1"))).isNotEqualTo(keys.of(from("41.224.1.2")))
                .doesNotContain("41.224");
        assertThat(keys.of(from("2001:db8:1:2::1"))).as("one connection").isEqualTo(keys.of(from("2001:db8:1:2:ffff::9")))
                .isNotEqualTo(keys.of(from("2001:db8:1:3::1")));
        assertThat(new VisitorKey().of(from("41.224.1.1"))).as("another process").isNotEqualTo(keys.of(from("41.224.1.1")));
    }

    /** Behind the proxy the address comes from a header, and Spring gives it in another form. The load test found it. */
    @Test
    void behindTheProxyEveryVisitorStillCountsAlone() {
        assertThat(keys.of(forwarded("41.224.1.1"))).isEqualTo(keys.of(from("41.224.1.1"))).isNotEqualTo(keys.of(forwarded("41.224.1.2")));
        assertThat(keys.of(forwarded("[2001:db8:1:2::1]"))).isEqualTo(keys.of(from("2001:db8:1:2::9")));
        assertThat(keys.of(forwarded("unknown"))).isNotEqualTo(keys.of(forwarded("41.224.1.1")));
    }

    private static ServerHttpRequest forwarded(String address) {
        return new ForwardedConfig().forwardedHeaderTransformer().apply(MockServerHttpRequest.get("/")
                .remoteAddress(new InetSocketAddress("172.18.0.2", 1000)).header("X-Forwarded-For", address).header("Forwarded", "for=" + INVENTED.incrementAndGet()).build());
    }

    @Test
    void theSiteSpeaksForItsVisitorButNobodyElseCan() {
        HttpHeaders passedOn = new HttpHeaders();
        keys.passOn(from("41.224.1.1"), passedOn);
        String signed = passedOn.getFirst(VisitorKey.HEADER);

        assertThat(keys.of(from("10.0.0.5", signed))).isEqualTo(keys.of(from("41.224.1.1")));
        for (String forged : new String[]{"", ".", "x", "x.y", "a" + signed, signed + "a", signed.substring(0, 43)}) {
            assertThat(keys.of(from("10.0.0.5", forged))).as(forged).isEqualTo(keys.of(from("10.0.0.5")));
        }
    }

    @Test
    void whatCostsMoreHasASmallerLimit() {
        Map.of("/api/v1/bookings", Limit.COSTLY, "/api/v1/payments", Limit.COSTLY, "/api/v1/me/closure", Limit.COSTLY,
                "/api/v1/%62ookings", Limit.COSTLY, "/api/v1/provider/activities/1/submit-review", Limit.COSTLY,
                "/api/v1/provider/stays-application/documents", Limit.COSTLY, "/api/v1/bookings/1/cancel", Limit.WRITES, "/api/v1/webhooks/payments/x", Limit.MESSAGES)
                .forEach((path, limit) -> assertThat(Limit.ofApi(MockServerHttpRequest.method(HttpMethod.POST, URI.create(path)).build())).as(path).isEqualTo(limit));
        assertThat(Limit.ofApi(MockServerHttpRequest.post("/api/v1/assistant/messages").build())).isEqualTo(Limit.ASSISTANT);
        assertThat(Limit.ofApi(MockServerHttpRequest.get("/api/v1/bookings").build())).isEqualTo(Limit.READS);
        assertThat(Limit.ofPage(MockServerHttpRequest.get("/fr").build())).isEqualTo(Limit.PAGES);
        assertThat(Limit.ofPage(MockServerHttpRequest.get("/assets/a.js").build())).isEqualTo(Limit.FILES);
    }

    private static MockServerHttpRequest from(String address, String... header) {
        var request = MockServerHttpRequest.get("/").remoteAddress(new InetSocketAddress(address, 1000));
        return (header.length == 0 ? request : request.header(VisitorKey.HEADER, header)).build();
    }
}
