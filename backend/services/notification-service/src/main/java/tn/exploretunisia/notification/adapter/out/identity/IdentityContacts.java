package tn.exploretunisia.notification.adapter.out.identity;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.notification.application.EmailSendException;
import tn.exploretunisia.notification.application.RecipientContacts;

import java.util.Optional;
import java.util.UUID;

/** identity-service, with an account that may only read contacts. */
@Component
@EnableConfigurationProperties(IdentityProperties.class)
class IdentityContacts implements RecipientContacts {

    private final RestClient http;
    private final ServiceToken token;

    IdentityContacts(IdentityProperties properties) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(2_000);
        requests.setReadTimeout(8_000);
        this.http = RestClient.builder().baseUrl(properties.url()).requestFactory(requests).build();
        this.token = new ServiceToken(properties.tokenUrl(), properties.clientId(), properties.clientSecret());
    }

    @Override
    public Optional<Contact> find(UUID userId, boolean closed) {
        String bearer = bearer();
        try {
            Contact contact = http.get().uri("/internal/contacts/{id}?closed={closed}", userId, closed)
                    .headers(headers -> headers.setBearerAuth(bearer)).retrieve().body(Contact.class);
            if (contact == null || contact.email() == null) {
                throw new EmailSendException("identity-service gave no address");
            }
            return Optional.of(contact);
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
