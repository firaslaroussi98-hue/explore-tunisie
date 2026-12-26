package tn.exploretunisia.identity.provider.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProviderApplicationTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Set<DocumentType> ON_LAND =
            EnumSet.of(DocumentType.IDENTITY, DocumentType.BUSINESS_REGISTRATION);

    @Test
    void aPermitIsOnlyRequiredAtSea() {
        assertThatThrownBy(() -> draft(true).submit(ON_LAND, NOW)).hasMessageContaining("SEA_PERMIT");

        ProviderApplication onLand = draft(false);
        onLand.submit(ON_LAND, NOW);
        assertThat(onLand.getStatus()).isEqualTo(ProviderApplication.Status.SUBMITTED);
    }

    @Test
    void onlyASubmittedApplicationIsDecided() {
        assertThatThrownBy(() -> draft(false).approve(NOW)).isInstanceOf(ProviderDomainException.class);

        ProviderApplication approved = submitted();
        approved.approve(NOW);
        assertThatThrownBy(() -> approved.reject("late", NOW)).isInstanceOf(ProviderDomainException.class);
    }

    @Test
    void aSubmittedApplicationIsFrozenUntilStaffAskForChanges() {
        ProviderApplication application = submitted();
        assertThatThrownBy(() -> application.change(true, NOW)).isInstanceOf(ProviderDomainException.class);

        application.requestChanges("The photo is unreadable", NOW);
        application.change(false, NOW);
        application.submit(ON_LAND, NOW);
        assertThat(application.getStatus()).isEqualTo(ProviderApplication.Status.SUBMITTED);
    }

    @Test
    void theApplicantAlwaysLearnsWhy() {
        assertThatThrownBy(() -> submitted().reject(" ", NOW)).isInstanceOf(ProviderDomainException.class);
        assertThatThrownBy(() -> submitted().requestChanges(null, NOW)).isInstanceOf(ProviderDomainException.class);
    }

    @ParameterizedTest
    @CsvSource({"text/html,100", "image/svg+xml,100", "application/pdf,0", "application/pdf,10485761"})
    void onlySmallDocumentsOfAKnownTypeAreAnnounced(String type, long size) {
        assertThatThrownBy(() -> ProviderDocument.announce(UUID.randomUUID(), DocumentType.IDENTITY, type, size, NOW))
                .isInstanceOf(ProviderDomainException.class);
    }

    private static ProviderApplication draft(boolean atSea) {
        return ProviderApplication.draft(UUID.randomUUID(), atSea, NOW);
    }

    private static ProviderApplication submitted() {
        ProviderApplication application = draft(false);
        application.submit(ON_LAND, NOW);
        return application;
    }
}
