package tn.exploretunisia.payment;

import org.springframework.boot.test.context.TestComponent;
import tn.exploretunisia.payment.payment.application.port.out.PaymentProvider;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** A payment company that does exactly what a test tells it. */
@TestComponent
public class ScriptedProvider implements PaymentProvider {

    public final Map<UUID, String> references = new ConcurrentHashMap<>();
    public final List<NewCheckout> started = new CopyOnWriteArrayList<>();
    public final List<String> refunded = new CopyOnWriteArrayList<>();
    public final List<String> asked = new CopyOnWriteArrayList<>();
    private final Map<String, Status> answers = new ConcurrentHashMap<>();
    /** What was really sent, in the same order as {@link #refunded}. */
    public final List<Long> amounts = new CopyOnWriteArrayList<>();
    public volatile boolean inPart;
    public volatile RuntimeException startFails;
    public volatile RuntimeException statusFails;
    public volatile RuntimeException refundFails;

    public void reset() {
        startFails = statusFails = refundFails = null;
        started.clear();
        refunded.clear();
        amounts.clear();
        inPart = true;
        asked.clear();
    }

    @Override
    public String name() {
        return "scripted";
    }

    @Override
    public Checkout start(NewCheckout checkout) {
        String reference = "ref-" + UUID.randomUUID();
        references.put(checkout.attemptId(), reference);
        started.add(checkout);
        answer(reference, State.PENDING);
        if (startFails != null) {
            throw startFails;
        }
        return new Checkout(reference, "https://pay.test/" + reference);
    }

    public void answer(String reference, State state) {
        NewCheckout checkout = started.stream().filter(one -> reference.equals(references.get(one.attemptId()))).findFirst().orElseThrow();
        answers.put(reference, new Status(state, checkout.attemptId(), checkout.amount(), checkout.currency()));
    }

    public void answer(String reference, Status status) {
        answers.put(reference, status);
    }

    /** The body is "eventId reference attemptId"; the header says whether it is signed. */
    @Override
    public Message readMessage(byte[] body, Map<String, String> headers) {
        if (!"yes".equals(headers.get("signed"))) {
            throw new ForgedMessageException("forged");
        }
        String[] parts = new String(body, StandardCharsets.UTF_8).split(" ");
        return new Message(parts[0], "payment", parts[1], parts.length > 2 ? UUID.fromString(parts[2]) : null);
    }

    @Override
    public Status status(String reference) {
        asked.add(reference);
        if (statusFails != null) {
            throw statusFails;
        }
        return answers.get(reference);
    }

    @Override
    public boolean refundsInPart() {
        return inPart;
    }

    @Override
    public String refund(String reference, UUID refundId, long amount, String currency) {
        refunded.add(reference);
        amounts.add(amount);
        if (refundFails != null) {
            throw refundFails;
        }
        return "refund-" + refundId;
    }
}
