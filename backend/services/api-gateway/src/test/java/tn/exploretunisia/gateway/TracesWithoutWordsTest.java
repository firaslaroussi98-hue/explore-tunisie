package tn.exploretunisia.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.headers.observation.GatewayContext;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import static org.assertj.core.api.Assertions.assertThat;

class TracesWithoutWordsTest {

    @Test
    void aTraceSaysWhichPageButNotWhatWasSearched() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("http://localhost/fr/activities?q=secret%20illness&page=2"));
        var context = new GatewayContext(new HttpHeaders(), exchange.getRequest(), exchange);
        var convention = new TracesWithoutWords();
        String all = convention.getHighCardinalityKeyValues(context) + " " + convention.getLowCardinalityKeyValues(context) + " " + convention.getContextualName(context);
        assertThat(all).contains("http://localhost/fr/activities").doesNotContain("secret", "page=2");
    }
}
