package tn.exploretunisia.notification.adapter.out.identity;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.notification.application.EmailSendException;

import java.util.Optional;

/** Asks identity-service with an account that may only read contacts. */
@Component
@EnableConfigurationProperties(IdentityProperties.class)
class IdentityHttp {

    private final RestClient http;
    private final ServiceToken token;

    IdentityHttp(IdentityProperties properties) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(2_000);
        requests.setReadTimeout(8_000);
        this.http = RestClient.builder().baseUrl(properties.url()).requestFactory(requests).build();
        this.token = new ServiceToken(properties.tokenUrl(), properties.clientId(), properties.clientSecret());
    }

    /**
     * @return empty when identity-service does not know it
     * @throws EmailSendException when it did not answer
     */
    <T> Optional<T> get(Class<T> type, String path, Object... values) {
        String bearer = bearer();
        try {
            T body = http.get().uri(path, values).headers(headers -> headers.setBearerAuth(bearer)).retrieve().body(type);
            if (body == null) {
                throw new EmailSendException("identity-service gave an empty answer");
            }
            return Optional.of(body);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (RestClientException ex) {
            throw new EmailSendException("identity-service did not answer: " + ex.getClass().getSimpleName());
        }
    }

    private String bearer() {
        try {
            return token.value();
        } catch (RestClientException ex) {
            throw new EmailSendException("no token from the login server: " + ex.getMessage());
        }
    }
}
