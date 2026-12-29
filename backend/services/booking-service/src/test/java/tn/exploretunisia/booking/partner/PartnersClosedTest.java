package tn.exploretunisia.booking.partner;

import org.junit.jupiter.api.Test;
import tn.exploretunisia.booking.partner.adapter.out.persistence.PartnerCopies;
import tn.exploretunisia.booking.partner.application.Referrals;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/** As in production until the lawyer has answered: no code counts, whatever is stored. */
class PartnersClosedTest {

    @Test
    void noCodeCounts() {
        PartnerCopies copies = mock(PartnerCopies.class);
        assertThat(new Referrals(copies, null, false).find("abcdefgh", UUID.randomUUID())).isEmpty();
        verifyNoInteractions(copies);
    }
}
