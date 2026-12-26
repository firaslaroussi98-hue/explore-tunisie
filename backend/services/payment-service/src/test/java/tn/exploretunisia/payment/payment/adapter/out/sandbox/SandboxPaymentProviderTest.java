package tn.exploretunisia.payment.payment.adapter.out.sandbox;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import tn.exploretunisia.payment.payment.adapter.out.sandbox.SandboxPaymentProvider.Outcome;
import tn.exploretunisia.payment.payment.adapter.out.sandbox.SandboxPaymentProvider.RefundOutcome;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.ForgedMessageException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.Message;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.NewCheckout;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.RefusedException;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.State;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider.UnavailableException;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SandboxPaymentProviderTest {

    private static final String SECRET = "only-for-this-test";
    private final BlockingQueue<Message> received = new LinkedBlockingQueue<>();
    private final NewCheckout checkout = new NewCheckout(UUID.randomUUID(), 100_000, "TND", "http://localhost/back", Instant.now().plusSeconds(60));
    private HttpServer server;
    private SandboxPaymentProvider sandbox;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            received.add(sandbox.readMessage(exchange.getRequestBody().readAllBytes(),
                    Map.of("x-sandbox-signature", exchange.getRequestHeaders().getFirst(SandboxPaymentProvider.SIGNATURE))));
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        sandbox = sandbox(new MockEnvironment(), "http://localhost:8080", SECRET);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private SandboxPaymentProvider sandbox(MockEnvironment environment, String site, String secret) {
        return sandbox(environment, site, secret, true);
    }

    private SandboxPaymentProvider sandbox(MockEnvironment environment, String site, String secret, boolean inPart) {
        return new SandboxPaymentProvider(JsonMapper.builder().build(), Clock.systemUTC(), environment, site,
                URI.create("http://localhost:" + server.getAddress().getPort() + "/"), secret, inPart);
    }

    @Test
    void itRefusesToStartInProductionOrForARealSite() {
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");
        assertThatThrownBy(() -> sandbox(production, "http://localhost:8080", SECRET)).hasMessageContaining("production");
        assertThatThrownBy(() -> sandbox(new MockEnvironment(), "https://exploretunisia.tn", SECRET)).hasMessageContaining("this computer");
        assertThatThrownBy(() -> sandbox(new MockEnvironment(), "http://localhost:8080", "short")).hasMessageContaining("16 characters");
    }

    @Test
    void itTellsAPaymentTwiceWithTheSameEvent() throws Exception {
        String reference = sandbox.start(checkout).reference();
        assertThat(sandbox.status(reference).state()).isEqualTo(State.PENDING);
        sandbox.decide(reference, Outcome.PAID_TOLD_TWICE, RefundOutcome.WORKS);
        sandbox.decide(reference, Outcome.REFUSED, RefundOutcome.WORKS);
        Message first = received.poll(5, TimeUnit.SECONDS), second = received.poll(5, TimeUnit.SECONDS);
        assertThat(first).isEqualTo(second);
        assertThat(first.attemptId()).isEqualTo(checkout.attemptId());
        assertThat(first.reference()).isEqualTo(reference);
        assertThat(sandbox.status(reference).state()).isEqualTo(State.SUCCEEDED);
        assertThat(sandbox.refund(reference, UUID.randomUUID(), 100_000, "TND")).startsWith("sbxrf_");
    }

    @Test
    void itCanStaySilentAndRefuseRefunds() throws Exception {
        String silent = sandbox.start(checkout).reference(), other = sandbox.start(checkout).reference();
        sandbox.decide(silent, Outcome.PAID_NEVER_TOLD, RefundOutcome.REFUSED);
        sandbox.decide(other, Outcome.PAID_NEVER_TOLD, RefundOutcome.NO_ANSWER);
        assertThat(received.poll(300, TimeUnit.MILLISECONDS)).isNull();
        assertThat(sandbox.status(silent).state()).isEqualTo(State.SUCCEEDED);
        assertThatThrownBy(() -> sandbox.refund(silent, UUID.randomUUID(), 100_000, "TND")).isInstanceOf(RefusedException.class);
        assertThatThrownBy(() -> sandbox.refund(other, UUID.randomUUID(), 100_000, "TND")).isInstanceOf(UnavailableException.class);
        assertThatThrownBy(() -> sandbox.status("sbx_unknown")).isInstanceOf(UnavailableException.class);
    }

    @Test
    void itReturnsAPartUnlessItIsLikeACompanyThatCannot() {
        for (boolean inPart : new boolean[]{true, false}) {
            sandbox = sandbox(new MockEnvironment(), "http://localhost:8080", SECRET, inPart);
            String reference = sandbox.start(checkout).reference();
            sandbox.decide(reference, Outcome.PAID_NEVER_TOLD, RefundOutcome.WORKS);
            assertThat(sandbox.refundsInPart()).isEqualTo(inPart);
            if (inPart) {
                assertThat(sandbox.refund(reference, UUID.randomUUID(), 50_000, "TND")).startsWith("sbxrf_");
            } else {
                assertThatThrownBy(() -> sandbox.refund(reference, UUID.randomUUID(), 50_000, "TND")).isInstanceOf(RefusedException.class);
            }
            assertThatThrownBy(() -> sandbox.refund(reference, UUID.randomUUID(), 100_001, "TND")).isInstanceOf(RefusedException.class);
        }
    }

    @Test
    void nobodyPaysAfterTheTimeLimit() {
        String reference = sandbox.start(new NewCheckout(UUID.randomUUID(), 1_000, "TND", "http://localhost/", Instant.now().minusSeconds(1))).reference();
        sandbox.decide(reference, Outcome.PAID_NEVER_TOLD, RefundOutcome.WORKS);
        assertThat(sandbox.status(reference).state()).isEqualTo(State.EXPIRED);
    }

    @Test
    void aMessageThatWasChangedOrIsOldIsForged() {
        byte[] body = "{\"eventId\":\"1\",\"type\":\"payment.succeeded\",\"reference\":\"r\"}".getBytes(StandardCharsets.UTF_8);
        byte[] changed = "{\"eventId\":\"1\",\"type\":\"payment.succeeded\",\"reference\":\"x\"}".getBytes(StandardCharsets.UTF_8);
        String now = sandbox.sign(body, Instant.now()), old = sandbox.sign(body, Instant.now().minusSeconds(400));
        assertThat(sandbox.readMessage(body, Map.of("X-Sandbox-Signature", now)).reference()).isEqualTo("r");
        assertForged(changed, now);
        assertForged(body, old);
        assertForged(body, "t=" + Instant.now().getEpochSecond() + old.substring(old.indexOf(',')));
        assertForged(body, "");
        assertForged(body, "nonsense");
        assertForged("not json".getBytes(StandardCharsets.UTF_8), sandbox.sign("not json".getBytes(StandardCharsets.UTF_8), Instant.now()));
        assertThatThrownBy(() -> sandbox.readMessage(body, Map.of())).isInstanceOf(ForgedMessageException.class);
    }

    private void assertForged(byte[] body, String signature) {
        assertThatThrownBy(() -> sandbox.readMessage(body, Map.of("X-Sandbox-Signature", signature))).isInstanceOf(ForgedMessageException.class);
    }
}
