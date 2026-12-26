package tn.exploretunisia.commons.security;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;

/** The access token of a service that calls another one (client credentials). Asked for again shortly before it ends. */
public class ServiceToken {

    private static final Duration MARGIN = Duration.ofSeconds(30);

    private record Token(String value, Instant until) {
    }

    private final RestClient http;
    private final String clientId;
    private final String clientSecret;
    private final ReentrantLock lock = new ReentrantLock();
    private volatile Token current = new Token(null, Instant.MIN);

    public ServiceToken(String tokenUrl, String clientId, String clientSecret) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(2_000);
        requests.setReadTimeout(5_000);
        this.http = RestClient.builder().baseUrl(tokenUrl).requestFactory(requests).build();
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    /** @throws RestClientException when the login server gives no token */
    public String value() {
        if (Instant.now().isBefore(current.until())) {
            return current.value();
        }
        lock.lock();
        try {
            if (!Instant.now().isBefore(current.until())) {
                current = fetch();
            }
            return current.value();
        } finally {
            lock.unlock();
        }
    }

    private Token fetch() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        Map<String, Object> answer = http.post().contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve()
                // Never a "not found" of its own: a caller would take it for the answer to its question.
                .onStatus(HttpStatusCode::isError, (request, response) -> {
                    throw new RestClientException("The login server answered " + response.getStatusCode().value());
                })
                .body(new ParameterizedTypeReference<>() {
                });
        if (answer == null || !(answer.get("access_token") instanceof String value)
                || !(answer.get("expires_in") instanceof Number seconds)) {
            throw new RestClientException("The login server returned no token");
        }
        return new Token(value, Instant.now().plusSeconds(seconds.longValue()).minus(MARGIN));
    }
}
