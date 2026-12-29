package tn.exploretunisia.identity.partner.application;

import org.slf4j.MDC;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.web.CorrelationIdFilter;
import tn.exploretunisia.identity.partner.adapter.out.persistence.PartnerProfileRepository;
import tn.exploretunisia.identity.partner.domain.PartnerProfile;

import java.util.UUID;

/** All events of a partner, in order, on one topic. Each carries the whole state that other services may know. */
@Component
public class PartnerEvents {

    static final String TOPIC = "identity.partner.v1";

    /** No contact details and no reason. @param code empty for a request that was refused */
    record State(UUID partnerId, UUID userId, String name, String code, String status) {
    }

    private final PartnerProfileRepository partners;
    private final OutboxRecorder outbox;
    private final JdbcClient jdbc;

    PartnerEvents(PartnerProfileRepository partners, OutboxRecorder outbox, JdbcClient jdbc) {
        this.partners = partners;
        this.outbox = outbox;
        this.jdbc = jdbc;
    }

    /** The copies of the name become empty like the profile, and what was sent with it is forgotten here. */
    public void erased(PartnerProfile partner) {
        jdbc.sql("UPDATE outbox_event SET payload = '{}' WHERE topic = ? AND aggregate_id = ? AND published_at IS NOT NULL")
                .params(TOPIC, partner.getId().toString()).update();
        publish("partner.erased.v1", partner);
    }

    public PartnerProfile publish(String eventType, PartnerProfile changed) {
        // Written first, because writing is what raises the version.
        PartnerProfile partner = partners.saveAndFlush(changed);
        String id = partner.getId().toString();
        outbox.record(TOPIC, "Partner", id, EventEnvelope.of(eventType, 1, id, partner.getVersion(), MDC.get(CorrelationIdFilter.MDC_KEY),
                new State(partner.getId(), partner.getKeycloakUserId(), partner.getName(), partner.getCode(), partner.getStatus().name())));
        return partner;
    }
}
