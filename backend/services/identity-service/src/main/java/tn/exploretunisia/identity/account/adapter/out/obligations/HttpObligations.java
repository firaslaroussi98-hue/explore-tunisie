package tn.exploretunisia.identity.account.adapter.out.obligations;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tn.exploretunisia.commons.security.ServiceToken;
import tn.exploretunisia.identity.account.application.Obligations;

import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/** Asks the two services directly, with an account that may ask nothing else. The gateway never routes /internal. */
@Component
@EnableConfigurationProperties(ObligationProperties.class)
class HttpObligations implements Obligations {

    /** With objects, so that a missing number is not read as zero. */
    private record BookingAnswer(Integer upcomingBookings, Integer waitingForPayment, Integer refundsStarting) {
    }

    private record PaymentAnswer(Integer openPayments, Integer openRefunds) {
    }

    private record SalesAnswer(Integer openBookings, Integer earnedBookings) {
    }

    private record AccountAnswer(Long balance, Integer settledBookings) {
    }

    private final RestClient http;
    private final ObligationProperties properties;
    private final ServiceToken token;

    HttpObligations(ObligationProperties properties) {
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(2_000);
        requests.setReadTimeout(5_000);
        this.http = RestClient.builder().requestFactory(requests).build();
        this.properties = properties;
        this.token = new ServiceToken(properties.tokenUrl(), properties.clientId(), properties.clientSecret());
    }

    @Override
    public Bookings bookings(UUID userId) {
        return bookings(HttpMethod.GET, "/internal/customers/{id}/obligations", userId);
    }

    @Override
    public Bookings stopBooking(UUID userId) {
        return bookings(HttpMethod.POST, "/internal/customers/{id}/closing", userId);
    }

    @Override
    public Payments payments(UUID userId) {
        return asking(() -> {
            PaymentAnswer answer = ask(HttpMethod.GET, properties.paymentUrl() + "/internal/customers/{id}/obligations", userId,
                    PaymentAnswer.class);
            return new Payments(answer.openPayments(), answer.openRefunds());
        });
    }

    @Override
    public Sales sales(UUID providerId) {
        return sales(HttpMethod.GET, "/internal/providers/{id}/obligations", providerId);
    }

    @Override
    public Sales stopSelling(UUID providerId) {
        return sales(HttpMethod.POST, "/internal/providers/{id}/closing", providerId);
    }

    @Override
    public Account account(UUID providerId) {
        return account("/internal/providers/{id}/obligations", providerId);
    }

    @Override
    public Sales referrals(UUID partnerId) {
        return sales(HttpMethod.GET, "/internal/partners/{id}/obligations", partnerId);
    }

    @Override
    public Sales stopReferring(UUID partnerId) {
        return sales(HttpMethod.POST, "/internal/partners/{id}/closing", partnerId);
    }

    @Override
    public Account partnerAccount(UUID partnerId) {
        return account("/internal/partners/{id}/obligations", partnerId);
    }

    private Account account(String path, UUID id) {
        return asking(() -> {
            AccountAnswer answer = ask(HttpMethod.GET, properties.paymentUrl() + path, id, AccountAnswer.class);
            return new Account(answer.balance(), answer.settledBookings());
        });
    }

    private Sales sales(HttpMethod method, String path, UUID id) {
        return asking(() -> {
            SalesAnswer answer = ask(method, properties.bookingUrl() + path, id, SalesAnswer.class);
            return new Sales(answer.openBookings(), answer.earnedBookings());
        });
    }

    private Bookings bookings(HttpMethod method, String path, UUID userId) {
        return asking(() -> {
            BookingAnswer answer = ask(method, properties.bookingUrl() + path, userId, BookingAnswer.class);
            return new Bookings(answer.upcomingBookings(), answer.waitingForPayment(), answer.refundsStarting());
        });
    }

    private <T> T ask(HttpMethod method, String url, UUID id, Class<T> type) {
        return http.method(method).uri(url, id).headers(headers -> headers.setBearerAuth(token.value())).retrieve().body(type);
    }

    private static <T> T asking(Supplier<T> question) {
        try {
            // Here, because a missing number would otherwise only fail once it is outside.
            return Objects.requireNonNull(question.get());
        } catch (RestClientException | NullPointerException ex) {
            throw new UnavailableException(ex);
        }
    }
}
