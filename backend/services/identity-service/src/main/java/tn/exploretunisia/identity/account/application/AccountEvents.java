package tn.exploretunisia.identity.account.application;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.identity.user.adapter.out.persistence.UserProfileRepository;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Instant;
import java.util.UUID;

/** The other services learn that an account was closed, restored or erased. They only ever get its number. */
@Component
class AccountEvents {

    static final String TOPIC = "identity.account.v1";
    static final String CLOSED = "account.closed.v1";
    static final String RESTORED = "account.restored.v1";
    static final String ERASED = "account.erased.v1";

    /**
     * @param language        of the page on which it was closed, for the last email
     * @param restorableUntil only of an account that was just closed
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record State(UUID userId, String language, Instant restorableUntil) {
    }

    private final UserProfileRepository users;
    private final OutboxRecorder outbox;

    AccountEvents(UserProfileRepository users, OutboxRecorder outbox) {
        this.users = users;
        this.outbox = outbox;
    }

    void publish(String type, UserProfile changed) {
        publish(type, changed, null, null);
    }

    void closed(UserProfile changed, String language, Instant restorableUntil) {
        publish(CLOSED, changed, language, restorableUntil);
    }

    private void publish(String type, UserProfile changed, String language, Instant restorableUntil) {
        // Written first, because writing is what raises the version.
        UserProfile user = users.saveAndFlush(changed);
        String id = user.getKeycloakUserId().toString();
        outbox.record(TOPIC, "Account", id, EventEnvelope.of(type, 1, id, user.getVersion(),
                MDC.get(CorrelationIdFilter.MDC_KEY), new State(user.getKeycloakUserId(), language, restorableUntil)));
    }
}
