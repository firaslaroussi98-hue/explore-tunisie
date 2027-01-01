package tn.exploretunisia.gateway;

import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpRequest;

import java.util.regex.Pattern;

/**
 * How much one person may ask for. Many phones share one address in Tunisia, so what needs no login stays generous;
 * what costs something needs a login and is counted per account.
 */
enum Limit {

    /** Files that never change: scripts, fonts, photos. */
    FILES(100, 400, 1),
    PAGES(10, 60, 1),
    READS(50, 100, 1),
    WRITES(5, 30, 1),
    /** Holds places, starts payments, stores files or sends something to staff: 30 at once, then one every two seconds. */
    COSTLY(1, 60, 2),
    /** Our computer works for seconds on each message: six at once, then one every ten seconds. */
    ASSISTANT(1, 60, 10),
    /** Before anybody is known. Keycloak itself slows down whoever guesses a password. */
    LOGIN(2, 60, 1),
    /** The payment company repeats a message that was refused, so nothing is lost. */
    MESSAGES(50, 200, 1);

    private static final Pattern COSTLY_PATHS = Pattern.compile("/api/v1/("
            + "bookings|bookings/[^/]+/review|payments(/.*)?|me/closure|reviews(/.*)?"
            + "|(me/provider|provider/stays)-application/(documents.*|submit)|provider/activities/[^/]+/(photos.*|submit-review))");

    private final int perSecond;
    private final int atOnce;
    private final int cost;

    Limit(int perSecond, int atOnce, int cost) {
        this.perSecond = perSecond;
        this.atOnce = atOnce;
        this.cost = cost;
    }

    static Limit ofApi(ServerHttpRequest request) {
        String path = Paths.of(request);
        if (path.startsWith("/api/v1/webhooks/")) {
            return MESSAGES;
        }
        if (request.getMethod() == HttpMethod.GET || request.getMethod() == HttpMethod.HEAD) {
            return READS;
        }
        if (path.startsWith("/api/v1/assistant/")) {
            return ASSISTANT;
        }
        return request.getMethod() == HttpMethod.POST && COSTLY_PATHS.matcher(path).matches() ? COSTLY : WRITES;
    }

    static Limit ofPage(ServerHttpRequest request) {
        String path = Paths.of(request);
        return path.startsWith("/assets/") || path.startsWith("/images/") || path.startsWith("/backoffice/") ? FILES : PAGES;
    }

    RedisRateLimiter.Config config() {
        return new RedisRateLimiter.Config().setReplenishRate(perSecond).setBurstCapacity(atOnce).setRequestedTokens(cost);
    }
}
