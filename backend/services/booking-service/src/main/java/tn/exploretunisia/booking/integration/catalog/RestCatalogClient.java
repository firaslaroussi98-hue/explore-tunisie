package tn.exploretunisia.booking.integration.catalog;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

/**
 * HTTP adapter for the catalog service using {@link RestClient} with explicit connect
 * and read timeouts so a slow dependency cannot exhaust booking-service threads.
 */
@Component
public class RestCatalogClient implements CatalogClient {

    private final RestClient restClient;

    public RestCatalogClient(
            @Value("${etx.clients.catalog.base-url:http://localhost:8082}") String baseUrl,
            @Value("${etx.clients.catalog.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${etx.clients.catalog.read-timeout-ms:3000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeoutMs);
        requestFactory.setReadTimeout(readTimeoutMs);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public ActivitySnapshot fetchPublishedActivity(UUID activityId) {
        try {
            ActivitySnapshot snapshot = restClient.get()
                    .uri("/api/v1/activities/{id}", activityId)
                    .retrieve()
                    .body(ActivitySnapshot.class);
            if (snapshot == null) {
                throw new ActivityNotAvailableException(activityId);
            }
            return snapshot;
        } catch (HttpClientErrorException.NotFound notFound) {
            throw new ActivityNotAvailableException(activityId);
        } catch (RestClientException ex) {
            throw new CatalogUnavailableException(activityId, ex);
        }
    }
}
