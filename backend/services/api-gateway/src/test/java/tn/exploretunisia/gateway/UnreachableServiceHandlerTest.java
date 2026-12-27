package tn.exploretunisia.gateway;

import io.lettuce.core.RedisException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.netty.internal.shaded.reactor.pool.PoolAcquirePendingLimitException;
import reactor.netty.internal.shaded.reactor.pool.PoolAcquireTimeoutException;

import java.io.IOException;
import java.net.ConnectException;
import java.time.Duration;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnreachableServiceHandlerTest {

    private final UnreachableServiceHandler handler = new UnreachableServiceHandler();

    static Stream<Throwable> temporary() {
        return Stream.of(new ConnectException("refused"), new IOException("closed before the answer"),
                new RedisConnectionFailureException("no Valkey"), new RedisException("not connected"),
                new PoolAcquireTimeoutException(Duration.ofSeconds(2)), new PoolAcquirePendingLimitException(400));
    }

    @ParameterizedTest
    @MethodSource("temporary")
    void aServiceThatIsGoneOrFullIsATemporaryProblem(Throwable error) {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/activities"));
        handler.handle(exchange, error).block();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(exchange.getResponse().getHeaders().getFirst("Retry-After")).isEqualTo("5");
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("\"code\":\"SERVICE_UNAVAILABLE\"");
    }

    @Test
    void aPersonReadsASentence() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/fr").accept(MediaType.TEXT_HTML));
        handler.handle(exchange, new ConnectException("refused")).block();
        assertThat(exchange.getResponse().getHeaders().getContentType()).hasToString("text/html;charset=UTF-8");
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("Réessayez", "أعد المحاولة", "Try again");
    }

    @Test
    void aFaultOfOursIsNotHidden() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/fr"));
        assertThatThrownBy(() -> handler.handle(exchange, new IllegalStateException("bug")).block()).hasMessage("bug");
    }
}
