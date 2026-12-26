package tn.exploretunisia.booking.booking.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * How much of the price comes back when the traveler cancels, by the time left until the start. Written as
 * {@code 72h:100 24h:50}. A booking keeps the terms it was made with.
 */
public record CancellationTerms(List<Step> steps) {

    /** @param before at least this long before the start; exactly this long still counts */
    public record Step(Duration before, int percent) {
    }

    public CancellationTerms {
        steps = List.copyOf(steps);
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            boolean first = i == 0;
            if (step.percent() < 1 || step.percent() > 100 || step.before().isNegative()
                    || !first && (steps.get(i - 1).before().compareTo(step.before()) <= 0 || steps.get(i - 1).percent() <= step.percent())) {
                throw new IllegalArgumentException("Less time left must give less back: " + steps);
            }
        }
        if (steps.isEmpty()) {
            throw new IllegalArgumentException("Cancellation terms need a step");
        }
    }

    public static CancellationTerms parse(String written) {
        return new CancellationTerms(Arrays.stream(written.strip().split(" +")).map(step -> {
            String[] parts = step.split("h:");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Not a cancellation step: " + step);
            }
            return new Step(Duration.ofHours(Long.parseLong(parts[0])), Integer.parseInt(parts[1]));
        }).toList());
    }

    /** Half a millime counts for the traveler. */
    public long refund(long total, Instant start, Instant now) {
        return steps.stream().filter(step -> stillCounts(step, start, now)).findFirst()
                .map(step -> Math.ceilDiv(Math.multiplyExact(total, step.percent()), 100)).orElse(0L);
    }

    /** The last moment at which what {@link #refund} says is still true; null once nothing comes back. */
    public Instant refundFalls(Instant start, Instant now) {
        return steps.stream().filter(step -> stillCounts(step, start, now)).findFirst()
                .map(step -> start.minus(step.before())).orElse(null);
    }

    private static boolean stillCounts(Step step, Instant start, Instant now) {
        return !now.isAfter(start.minus(step.before()));
    }

    @Override
    public String toString() {
        return steps.stream().map(step -> step.before().toHours() + "h:" + step.percent()).collect(Collectors.joining(" "));
    }
}
