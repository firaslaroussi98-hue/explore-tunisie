package tn.exploretunisia.payment.payment.adapter.out.sandbox;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * A payment company that does not exist, for development and tests. No money moves. It keeps its own records in
 * memory, has its own page ({@link SandboxPage}) and sends signed messages over HTTP, like a real one, including its
 * faults. It refuses to start in production and on any address other than this computer.
 */
@Component
@ConditionalOnProperty(name = "etx.payment.provider", havingValue = "sandbox")
public class SandboxPaymentProvider implements PaymentProvider {

    public static final String NAME = "sandbox";
    public static final String SIGNATURE = "X-Sandbox-Signature";
    private static final Logger log = LoggerFactory.getLogger(SandboxPaymentProvider.class);
    private static final Duration OLDEST_MESSAGE = Duration.ofMinutes(5);

    /** What the person testing wants to happen. */
    public enum Outcome {
        PAID(1, 0), PAID_TOLD_TWICE(2, 0), PAID_TOLD_LATE(1, 20), PAID_NEVER_TOLD(0, 0), REFUSED(1, 0);

        final int messages;
        final int delaySeconds;

        Outcome(int messages, int delaySeconds) {
            this.messages = messages;
            this.delaySeconds = delaySeconds;
        }
    }

    public enum RefundOutcome {WORKS, REFUSED, NO_ANSWER}

    record Session(String reference, NewCheckout checkout, State state, RefundOutcome refund) {
    }

    private record Body(String eventId, String type, String reference, UUID attemptId) {
    }

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json;
    private final Clock clock;
    private final String site;
    private final URI messagesTo;
    private final byte[] secret;
    private final boolean refundsInPart;

    public SandboxPaymentProvider(JsonMapper json, Clock clock, Environment environment,
                                  @Value("${etx.payment.site-url}") String site,
                                  @Value("${etx.payment.sandbox.messages-to}") URI messagesTo,
                                  @Value("${etx.payment.sandbox.secret:}") String secret,
                                  @Value("${etx.payment.sandbox.refunds-in-part:true}") boolean refundsInPart) {
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            throw new IllegalStateException("The payment sandbox must never run in production");
        }
        if (!List.of("localhost", "127.0.0.1").contains(String.valueOf(URI.create(site).getHost()))) {
            throw new IllegalStateException("The payment sandbox only runs on this computer, not for " + site);
        }
        if (secret.length() < 16) {
            throw new IllegalStateException("The payment sandbox needs etx.payment.sandbox.secret, 16 characters or more");
        }
        this.json = json;
        this.clock = clock;
        this.site = site;
        this.messagesTo = messagesTo;
        this.refundsInPart = refundsInPart;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public Checkout start(NewCheckout checkout) {
        String reference = "sbx_" + UUID.randomUUID();
        sessions.put(reference, new Session(reference, checkout, State.PENDING, RefundOutcome.WORKS));
        return new Checkout(reference, site + "/api/v1/payments/sandbox/" + reference);
    }

    Optional<Session> session(String reference) {
        return Optional.ofNullable(sessions.get(reference));
    }

    /** What the person chose on the page. Only the first choice counts, and none after the time limit. */
    void decide(String reference, Outcome outcome, RefundOutcome refund) {
        State state = outcome == Outcome.REFUSED ? State.FAILED : State.SUCCEEDED;
        boolean[] changed = {false};
        Session session = sessions.computeIfPresent(reference, (key, old) -> {
            changed[0] = old.state() == State.PENDING && Instant.now(clock).isBefore(old.checkout().expiresAt());
            return changed[0] ? new Session(key, old.checkout(), state, refund) : old;
        });
        if (session == null || !changed[0]) {
            return;
        }
        Body body = new Body(UUID.randomUUID().toString(), state == State.SUCCEEDED ? "payment.succeeded" : "payment.failed",
                reference, session.checkout().attemptId());
        for (int i = 0; i < outcome.messages; i++) {
            CompletableFuture.runAsync(() -> deliver(json.writeValueAsBytes(body)),
                    CompletableFuture.delayedExecutor(outcome.delaySeconds, TimeUnit.SECONDS));
        }
    }

    private void deliver(byte[] body) {
        try {
            HttpResponse<Void> answer = http.send(HttpRequest.newBuilder(messagesTo).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json").header(SIGNATURE, sign(body, Instant.now(clock)))
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(), HttpResponse.BodyHandlers.discarding());
            if (answer.statusCode() / 100 != 2) {
                log.error("The message of the sandbox was refused with {}", answer.statusCode());
            }
        } catch (java.io.IOException ex) {
            log.error("The message of the sandbox did not arrive", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public Message readMessage(byte[] body, Map<String, String> headers) {
        String header = headers.entrySet().stream().filter(one -> one.getKey().equalsIgnoreCase(SIGNATURE))
                .map(Map.Entry::getValue).findFirst().orElseThrow(() -> new ForgedMessageException("The signature is missing"));
        Instant at;
        try {
            at = Instant.ofEpochSecond(Long.parseLong(header.substring(2, header.indexOf(','))));
        } catch (RuntimeException ex) {
            throw new ForgedMessageException("The signature cannot be read");
        }
        if (!MessageDigest.isEqual(sign(body, at).getBytes(StandardCharsets.US_ASCII), header.getBytes(StandardCharsets.US_ASCII))) {
            throw new ForgedMessageException("The signature is wrong");
        }
        if (Duration.between(at, Instant.now(clock)).abs().compareTo(OLDEST_MESSAGE) > 0) {
            throw new ForgedMessageException("The message is too old");
        }
        try {
            Body read = json.readValue(body, Body.class);
            if (read.eventId() == null || read.type() == null || read.reference() == null) {
                throw new ForgedMessageException("The message is incomplete");
            }
            return new Message(read.eventId(), read.type(), read.reference(), read.attemptId());
        } catch (JacksonException ex) {
            throw new ForgedMessageException("The message cannot be read");
        }
    }

    /** {@code t=<seconds>,v1=<HMAC-SHA256 of "seconds.body">}: a message cannot be changed, nor sent again later. */
    public String sign(byte[] body, Instant at) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            mac.update((at.getEpochSecond() + ".").getBytes(StandardCharsets.US_ASCII));
            return "t=" + at.getEpochSecond() + ",v1=" + HexFormat.of().formatHex(mac.doFinal(body));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Override
    public Status status(String reference) {
        Session session = known(reference);
        boolean over = session.state() == State.PENDING && Instant.now(clock).isAfter(session.checkout().expiresAt());
        return new Status(over ? State.EXPIRED : session.state(), session.checkout().attemptId(), session.checkout().amount(),
                session.checkout().currency());
    }

    @Override
    public boolean refundsInPart() {
        return refundsInPart;
    }

    @Override
    public String refund(String reference, UUID refundId, long amount, String currency) {
        Session session = known(reference);
        boolean possible = amount == session.checkout().amount() || refundsInPart && amount > 0 && amount < session.checkout().amount();
        if (session.state() != State.SUCCEEDED || !possible || session.refund() == RefundOutcome.REFUSED) {
            throw new RefusedException("The sandbox refuses this refund");
        }
        if (session.refund() == RefundOutcome.NO_ANSWER) {
            throw new UnavailableException("The sandbox does not answer");
        }
        return "sbxrf_" + refundId;
    }

    private Session known(String reference) {
        return session(reference).orElseThrow(() -> new UnavailableException("The sandbox was restarted and forgot " + reference));
    }
}
