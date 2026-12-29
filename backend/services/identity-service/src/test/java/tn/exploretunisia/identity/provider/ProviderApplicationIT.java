package tn.exploretunisia.identity.provider;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ProviderPublicResponse;
import tn.exploretunisia.commons.storage.PrivateStorage;
import tn.exploretunisia.identity.provider.application.ProviderApplicationService;
import tn.exploretunisia.identity.provider.application.ProviderApplicationService.Business;
import tn.exploretunisia.identity.provider.application.ProviderDocumentService;
import tn.exploretunisia.identity.provider.application.ProviderDocumentService.AnnouncedUpload;
import tn.exploretunisia.identity.provider.application.ForgottenDrafts;
import tn.exploretunisia.identity.provider.application.ProviderNames;
import tn.exploretunisia.identity.provider.application.ProviderService;
import tn.exploretunisia.identity.user.application.UserService;
import tn.exploretunisia.identity.provider.domain.DocumentType;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;
import tn.exploretunisia.identity.provider.domain.ProviderDocument;
import tn.exploretunisia.identity.provider.domain.ProviderDomainException;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;
import tn.exploretunisia.testsupport.TestInfrastructure;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;

import static tn.exploretunisia.identity.provider.domain.ProviderApplication.Purpose.BUSINESS;
import static tn.exploretunisia.identity.provider.domain.ProviderApplication.Purpose.STAYS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The whole application on real PostgreSQL and a real storage, including what an attacker would try. */
@SpringBootTest
@ActiveProfiles("test")
@Tag("integration")
class ProviderApplicationIT {

    private static final byte[] PDF = "%PDF-1.7 a small document".getBytes(StandardCharsets.US_ASCII);

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
        TestInfrastructure.storage(registry);
        TestInfrastructure.scanner(registry);
    }

    @Autowired
    private ProviderApplicationService applications;
    @Autowired
    private UserService users;
    @Autowired
    private ProviderDocumentService documents;
    @Autowired
    private ProviderService providers;
    @Autowired
    private ProviderNames names;
    @Autowired
    private ForgottenDrafts drafts;
    @Autowired
    private PrivateStorage storage;
    @Autowired
    private JdbcClient jdbc;

    private final HttpClient http = HttpClient.newHttpClient();
    private final UUID applicant = UUID.randomUUID();
    private final UUID moderator = UUID.randomUUID();

    @BeforeEach
    void start() {
        signIn(applicant);
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void aPersonAppliesAndBecomesAProvider() throws Exception {
        UUID application = submitted();

        signIn(moderator);
        assertThat(applications.list(ProviderApplication.Status.SUBMITTED, PageRequest.of(0, 50)).getContent())
                .extracting(found -> found.application().getId()).contains(application);
        ProviderProfile provider = applications.approve(application, version(application)).provider();

        assertThat(provider.isActive()).isTrue();
        assertThat(provider.isAccessPending()).as("Keycloak must still be told").isTrue();
        assertThat(providers.getPublic(provider.getId()).getBusinessName()).isEqualTo("Djerba Kayak");
        assertThat(ProviderPublicResponse.from(providers.getPublic(provider.getId())).memberSince()).as("not the date of the draft")
                .isEqualTo(applications.get(application).application().getDecidedAt());
        assertThat(auditedBy(moderator, "PROVIDER_APPLICATION_APPROVED", application)).isOne();
        assertThat(events("provider.approved.v1", provider.getId())).isOne();

        applications.suspend(provider.getId(), "Several complaints");
        assertThatThrownBy(() -> providers.getPublic(provider.getId())).isInstanceOf(ResourceNotFoundException.class);
        assertThat(auditedBy(moderator, "PROVIDER_SUSPENDED", provider.getId())).isOne();
        applications.reactivate(provider.getId());
        assertThat(providers.getPublic(provider.getId()).isActive()).isTrue();

        signIn(applicant);
        providers.updateCurrentProvider("Djerba Kayak Club", null, null, null, null);
        assertThat(providers.getPublic(provider.getId()).getBusinessName()).as("staff have not read it").isEqualTo("Djerba Kayak");
        assertThatThrownBy(() -> names.accept(provider.getId(), "Djerba Kayak Club")).as("not by themselves")
                .isInstanceOf(ProviderDomainException.class);
        signIn(moderator);
        names.accept(provider.getId(), "Djerba Kayak Club");
        assertThat(providers.getPublic(provider.getId()).getBusinessName()).isEqualTo("Djerba Kayak Club");
        assertThat(auditedBy(moderator, "PROVIDER_NAME_ACCEPTED", provider.getId())).isOne();
        assertThat(jdbc.sql("SELECT payload::json->'payload'->>'status' || ' ' || (payload::json->'payload'->>'businessName') "
                        + "FROM outbox_event WHERE topic = 'identity.provider.v1' AND aggregate_id = ? ORDER BY sequence")
                .param(provider.getId().toString()).query(String.class).list())
                .containsExactly("ACTIVE Djerba Kayak", "SUSPENDED Djerba Kayak", "ACTIVE Djerba Kayak",
                        "ACTIVE Djerba Kayak", "ACTIVE Djerba Kayak Club");
        assertThat(jdbc.sql("SELECT (payload::json->>'aggregateVersion')::bigint FROM outbox_event "
                        + "WHERE aggregate_id = ? ORDER BY sequence")
                .param(provider.getId().toString()).query(Long.class).list()).isSorted().doesNotHaveDuplicates();
    }

    @Test
    void aNewNameIsDecidedAsItWasReadAndTheOldOneStaysWhenItIsRefused() throws Exception {
        UUID application = submitted();
        signIn(moderator);
        UUID provider = applications.approve(application, version(application)).provider().getId();
        signIn(applicant);
        providers.updateCurrentProvider("Ministry of Tourism", null, null, null, null);
        signIn(moderator);
        assertThat(names.waiting(PageRequest.of(0, 100)).getContent()).extracting(ProviderProfile::getId).contains(provider);
        signIn(applicant);
        providers.updateCurrentProvider("Ministry of Tours", null, null, null, null);
        signIn(moderator);
        assertThatThrownBy(() -> names.accept(provider, "Ministry of Tourism")).isInstanceOf(ProviderDomainException.class)
                .hasMessageContaining("any more");
        names.refuse(provider, "Ministry of Tours", "You are not a ministry");
        assertThatThrownBy(() -> names.accept(provider, "Ministry of Tours")).isInstanceOf(ProviderDomainException.class);
        assertThat(events("provider.name-refused.v1", provider)).isOne();
        assertThat(auditedBy(moderator, "PROVIDER_NAME_REFUSED", provider)).isOne();

        signIn(applicant);
        ProviderProfile mine = providers.getCurrentProvider();
        assertThat(mine.getBusinessName()).isEqualTo("Djerba Kayak");
        assertThat(mine.getNameRefusalReason()).isEqualTo("You are not a ministry");
        providers.updateCurrentProvider("Another", null, null, null, null);
        assertThat(providers.updateCurrentProvider("Djerba Kayak", null, null, null, null).getProposedName()).as("taken back").isNull();
        assertThat(jdbc.sql("SELECT count(*) FROM record_history WHERE data::text LIKE '%Ministry%' OR data::text LIKE '%ministry%'")
                .query(Long.class).single()).as("the history never keeps names").isZero();
    }

    @Test
    void theDocumentsOfAForgottenDraftGoAfterAWarning() throws Exception {
        UUID forgotten = saveAndUpload();
        UUID provider = applications.getOwn().provider().getId();
        String key = jdbc.sql("SELECT object_key FROM provider_document WHERE application_id = ? LIMIT 1").param(forgotten).query(String.class).single();
        untouchedFor(forgotten, 59);
        drafts.run();
        assertThat(events("provider.application.reminder.v1", provider)).isZero();

        // Never without a warning, also when nothing ran for a long time.
        untouchedFor(forgotten, 200);
        drafts.run();
        drafts.run();
        assertThat(events("provider.application.reminder.v1", provider)).isOne();
        assertThat(rows(forgotten)).isEqualTo(2);

        jdbc.sql("UPDATE provider_application SET reminded_at = now() - interval '29 days' WHERE id = ?").param(forgotten).update();
        drafts.run();
        assertThat(rows(forgotten)).isEqualTo(2);
        jdbc.sql("UPDATE provider_application SET reminded_at = now() - interval '31 days' WHERE id = ?").param(forgotten).update();
        drafts.run();
        assertThat(rows(forgotten)).isZero();
        assertThat(storage.size(key)).isEmpty();
        assertThat(applications.getOwn().application().getStatus()).isEqualTo(ProviderApplication.Status.DRAFT);
    }

    @Test
    void whoComesBackAfterTheWarningKeepsTheDocuments() throws Exception {
        UUID draft = saveAndUpload();
        untouchedFor(draft, 61);
        drafts.run();
        save(false);
        jdbc.sql("UPDATE provider_application SET reminded_at = now() - interval '95 days', updated_at = now() - interval '92 days' WHERE id = ?")
                .param(draft).update();
        jdbc.sql("UPDATE provider_document SET created_at = now() - interval '92 days' WHERE application_id = ?").param(draft).update();
        drafts.run();
        assertThat(rows(draft)).as("warned before the last change: a new warning first").isEqualTo(2);
        assertThat(events("provider.application.reminder.v1", applications.getOwn().provider().getId())).isEqualTo(2);
        untouchedFor(draft, 100);
        upload(DocumentType.IDENTITY);
        jdbc.sql("UPDATE provider_application SET reminded_at = now() - interval '31 days' WHERE id = ?").param(draft).update();
        drafts.run();
        assertThat(rows(draft)).as("a new document is a change").isEqualTo(3);
    }

    private void untouchedFor(UUID application, int days) {
        jdbc.sql("UPDATE provider_application SET updated_at = now() - make_interval(days => ?) WHERE id = ?").params(days, application).update();
        jdbc.sql("UPDATE provider_document SET created_at = now() - make_interval(days => ?), upload_removed = true WHERE application_id = ?")
                .params(days, application).update();
    }

    @Test
    void aProviderMaySellTripsWithNightsOnceTheLicenceIsChecked() throws Exception {
        assertThatThrownBy(applications::startStays).as("not a provider").isInstanceOf(ResourceNotFoundException.class);
        UUID business = submitted();
        assertThatThrownBy(applications::startStays).as("not approved yet").isInstanceOf(ProviderDomainException.class);
        signIn(moderator);
        UUID provider = applications.approve(business, version(business)).provider().getId();

        signIn(applicant);
        UUID stays = applications.startStays().application().getId();
        assertThat(applications.startStays().application().getId()).as("the same draft").isEqualTo(stays);
        assertThatThrownBy(() -> documents.announce(STAYS, DocumentType.IDENTITY, "application/pdf", 5)).isInstanceOf(ProviderDomainException.class);
        assertThatThrownBy(applications::submitStays).hasMessageContaining("TRAVEL_LICENCE");
        upload(STAYS, DocumentType.TRAVEL_LICENCE);
        applications.submitStays();
        assertThatThrownBy(() -> applications.approve(stays, version(stays))).as("not by themselves").isInstanceOf(ProviderDomainException.class);
        assertThat(applications.getOwn().application().getId()).as("the business stays its own application").isEqualTo(business);

        signIn(moderator);
        assertThat(applications.list(ProviderApplication.Status.SUBMITTED, PageRequest.of(0, 50)).getContent())
                .extracting(found -> found.application().getId()).contains(stays);
        assertThat(applications.approve(stays, version(stays)).provider().isStaysAllowed()).isTrue();
        assertThat(auditedBy(moderator, "PROVIDER_STAYS_APPROVED", stays)).isOne();
        assertThat(events("provider.approved.v1", provider)).as("only of the business").isOne();
        assertThat(staysIn("provider.stays-approved.v1", provider)).isEqualTo("true");

        applications.withdrawStays(provider, "The licence has expired");
        assertThat(applications.get(stays).provider().isStaysAllowed()).isFalse();
        assertThat(auditedBy(moderator, "PROVIDER_STAYS_WITHDRAWN", stays)).isOne();
        assertThat(staysIn("provider.stays-withdrawn.v1", provider)).isEqualTo("false");
        assertThatThrownBy(() -> applications.withdrawStays(provider, "Again")).isInstanceOf(ProviderDomainException.class);

        signIn(applicant);
        assertThat(applications.getStays().application().getDecisionReason()).isEqualTo("The licence has expired");
        assertThat(applications.startStays().application().getId()).as("a new one may be sent").isNotEqualTo(stays);
    }

    @Test
    void nobodyGetsALicenceWhileTheyAreSuspended() throws Exception {
        UUID business = submitted();
        signIn(moderator);
        UUID provider = applications.approve(business, version(business)).provider().getId();
        signIn(applicant);
        UUID stays = applications.startStays().application().getId();
        upload(STAYS, DocumentType.TRAVEL_LICENCE);
        applications.submitStays();
        signIn(moderator);
        applications.suspend(provider, "Several complaints");
        assertThatThrownBy(() -> applications.approve(stays, version(stays))).isInstanceOf(ProviderDomainException.class);
        assertThat(applications.get(stays).application().getStatus()).isEqualTo(ProviderApplication.Status.SUBMITTED);
    }

    private String staysIn(String event, UUID provider) {
        return jdbc.sql("SELECT payload::json->'payload'->>'staysAllowed' FROM outbox_event WHERE event_type = ? AND aggregate_id = ?")
                .params(event, provider.toString()).query(String.class).single();
    }

    @Test
    void anApplicantHasNoPublicPageAndCannotDecideAlone() throws Exception {
        UUID application = submitted();
        UUID provider = applications.getOwn().provider().getId();

        assertThatThrownBy(() -> providers.getPublic(provider)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> applications.approve(application, version(application))).isInstanceOf(ProviderDomainException.class)
                .hasMessageContaining("Another staff member");
    }

    @Test
    void aDecisionIsRefusedWhenTheApplicationChangedSinceItWasRead() throws Exception {
        UUID application = submitted();
        signIn(moderator);
        long read = version(application);
        applications.requestChanges(application, read, "The address is missing");
        assertThatThrownBy(() -> applications.approve(application, read)).isInstanceOf(ProviderDomainException.class);

        signIn(applicant);
        save(false);
        long sentAgain = applications.submitOwn().application().getVersion();
        signIn(moderator);
        assertThatThrownBy(() -> applications.approve(application, read))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(auditedBy(moderator, "PROVIDER_APPLICATION_APPROVED", application)).isZero();
        assertThat(applications.approve(application, sentAgain).provider().isActive()).isTrue();
    }

    @Test
    void afterARejectionANewApplicationStartsAndOldDocumentsGoAfter90Days() throws Exception {
        UUID rejected = submitted();
        signIn(moderator);
        applications.reject(rejected, version(rejected), "The registration has expired");
        signIn(applicant);
        assertThat(applications.getOwn().application().getDecisionReason()).isEqualTo("The registration has expired");
        assertThat(save(false).application().getId()).isNotEqualTo(rejected);

        jdbc.sql("UPDATE provider_application SET decided_at = now() - interval '89 days' WHERE id = ?")
                .param(rejected).update();
        documents.cleanUp();
        assertThat(rows(rejected)).isEqualTo(2);

        String key = jdbc.sql("SELECT object_key FROM provider_document WHERE application_id = ? LIMIT 1")
                .param(rejected).query(String.class).single();
        assertThat(storage.size(key)).isPresent();
        jdbc.sql("UPDATE provider_application SET decided_at = now() - interval '91 days' WHERE id = ?")
                .param(rejected).update();
        documents.cleanUp();
        assertThat(rows(rejected)).isZero();
        assertThat(storage.size(key)).isEmpty();
    }

    @Test
    void theStorageRefusesAnotherSizeAnotherTypeAndStrangers() throws Exception {
        save(false);
        AnnouncedUpload upload = documents.announce(BUSINESS, DocumentType.IDENTITY, "application/pdf", PDF.length);

        assertThat(put(upload, new byte[PDF.length + 1], "application/pdf")).isEqualTo(403);
        assertThat(put(upload, PDF, "text/html")).isEqualTo(403);
        URI unsigned = URI.create(upload.upload().url().toString().replaceAll("\\?.*", ""));
        assertThat(http.send(HttpRequest.newBuilder(unsigned).build(), HttpResponse.BodyHandlers.discarding())
                .statusCode()).isEqualTo(403);
        assertThatThrownBy(() -> documents.complete(BUSINESS, upload.document().getId())).hasMessageContaining("not arrived");
        assertThat(put(upload, PDF, "application/pdf")).as("a retry still works").isEqualTo(200);
        assertThat(documents.complete(BUSINESS, upload.document().getId()).isReady()).isTrue();
    }

    @Test
    void aFileThatIsNotWhatItClaimsIsRemoved() throws Exception {
        save(false);
        byte[] page = "<script>alert(1)</script>".getBytes(StandardCharsets.US_ASCII);
        AnnouncedUpload upload = documents.announce(BUSINESS, DocumentType.IDENTITY, "application/pdf", page.length);
        assertThat(put(upload, page, "application/pdf")).isEqualTo(200);

        assertThatThrownBy(() -> documents.complete(BUSINESS, upload.document().getId())).hasMessageContaining("not the announced");
        assertThat(storage.size(upload.document().getUploadKey())).isEmpty();
        assertThat(storage.size(upload.document().getObjectKey())).isEmpty();
        assertThat(applications.getOwn().documents()).isEmpty();
    }

    /** The harmless test file of the antivirus industry, hidden inside a real PDF. In two parts, or this file is one too. */
    @Test
    void aVirusInsideAPdfIsFoundAndRemoved() throws Exception {
        save(false);
        String virus = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-" + "ANTIVIRUS-TEST-FILE!$H+H*";
        byte[] file = ("%PDF-1.4\n1 0 obj\n<< /Type /EmbeddedFile /Length " + virus.length() + " >>\nstream\n" + virus
                + "\nendstream\nendobj\ntrailer\n<< /Root 1 0 R >>\n%%EOF\n").getBytes(StandardCharsets.US_ASCII);
        AnnouncedUpload upload = documents.announce(BUSINESS, DocumentType.IDENTITY, "application/pdf", file.length);
        assertThat(put(upload, file, "application/pdf")).isEqualTo(200);

        assertThatThrownBy(() -> documents.complete(BUSINESS, upload.document().getId())).isInstanceOf(ProviderDomainException.class);
        assertThat(storage.size(upload.document().getUploadKey())).isEmpty();
        assertThat(storage.size(upload.document().getObjectKey())).isEmpty();
    }

    @Test
    void writingAgainAfterTheCheckDoesNotChangeTheDocument() throws Exception {
        UUID application = save(false).application().getId();
        AnnouncedUpload upload = documents.announce(BUSINESS, DocumentType.IDENTITY, "application/pdf", PDF.length);
        put(upload, PDF, "application/pdf");
        ProviderDocument checked = documents.complete(BUSINESS, upload.document().getId());

        byte[] other = "<script>".repeat(4).substring(0, PDF.length).getBytes(StandardCharsets.US_ASCII);
        assertThat(put(upload, other, "application/pdf")).as("the link itself is still valid").isEqualTo(200);

        upload(DocumentType.BUSINESS_REGISTRATION);
        applications.submitOwn();
        signIn(moderator);
        assertThat(download(documents.open(application, checked.getId()).url()).body()).isEqualTo(PDF);
    }

    @Test
    void aFileThatArrivesAfterItsDocumentWasRemovedIsRemovedToo() throws Exception {
        save(false);
        AnnouncedUpload upload = documents.announce(BUSINESS, DocumentType.IDENTITY, "application/pdf", PDF.length);
        documents.delete(BUSINESS, upload.document().getId());
        assertThat(applications.getOwn().documents()).isEmpty();
        assertThat(put(upload, PDF, "application/pdf")).as("the link itself is still valid").isEqualTo(200);

        makeOld(upload);
        documents.cleanUp();
        assertThat(storage.size(upload.document().getUploadKey())).isEmpty();
        assertThat(rows(upload.document().getApplicationId())).isZero();
    }

    @Test
    void aFileThatArrivesAfterTheCheckIsRemovedAndTheDocumentStays() throws Exception {
        save(false);
        AnnouncedUpload upload = documents.announce(BUSINESS, DocumentType.IDENTITY, "application/pdf", PDF.length);
        put(upload, PDF, "application/pdf");
        documents.complete(BUSINESS, upload.document().getId());
        put(upload, PDF, "application/pdf");

        makeOld(upload);
        documents.cleanUp();
        assertThat(storage.size(upload.document().getUploadKey())).isEmpty();
        assertThat(storage.size(upload.document().getObjectKey())).isPresent();
        assertThat(applications.getOwn().documents()).hasSize(1);
    }

    @Test
    void removingDocumentsDoesNotAllowEndlessUploads() {
        save(false);
        assertThatThrownBy(() -> {
            for (int i = 0; i < 100; i++) {
                documents.delete(BUSINESS, documents.announce(BUSINESS, DocumentType.IDENTITY, "application/pdf", 5).document().getId());
            }
        }).isInstanceOf(ProviderDomainException.class).hasMessageContaining("At most");
    }

    @Test
    void someoneElsesDocumentDoesNotExist() throws Exception {
        saveAndUpload();
        UUID document = applications.getOwn().documents().getFirst().getId();
        signIn(UUID.randomUUID());
        save(false);

        assertThatThrownBy(() -> documents.delete(BUSINESS, document)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> documents.complete(BUSINESS, document)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void everyOpeningByStaffIsLoggedAndDownloadsTheFile() throws Exception {
        UUID application = submitted();
        UUID document = applications.getOwn().documents().getFirst().getId();
        signIn(moderator);

        HttpResponse<byte[]> file = download(documents.open(application, document).url());
        assertThat(file.statusCode()).isEqualTo(200);
        assertThat(file.headers().firstValue("Content-Disposition")).hasValueSatisfying(
                value -> assertThat(value).startsWith("attachment"));
        documents.open(application, document);
        assertThat(auditedBy(moderator, "PROVIDER_DOCUMENT_OPENED", document)).isEqualTo(2);
        assertThatThrownBy(() -> documents.open(UUID.randomUUID(), document))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void aSubmittedApplicationIsFrozenAndNeedsItsDocuments() throws Exception {
        save(true);
        upload(DocumentType.IDENTITY);
        upload(DocumentType.BUSINESS_REGISTRATION);
        assertThatThrownBy(applications::submitOwn).hasMessageContaining("SEA_PERMIT");
        upload(DocumentType.SEA_PERMIT);
        applications.submitOwn();

        UUID document = applications.getOwn().documents().getFirst().getId();
        assertThatThrownBy(() -> documents.delete(BUSINESS, document)).isInstanceOf(ProviderDomainException.class);
        assertThatThrownBy(() -> save(false)).isInstanceOf(ProviderDomainException.class);
        assertThatThrownBy(() -> documents.announce(BUSINESS, DocumentType.IDENTITY, "application/pdf", 5))
                .isInstanceOf(ProviderDomainException.class);
    }

    @Test
    void unfinishedUploadsAreRemovedAfterAnHour() throws Exception {
        save(false);
        AnnouncedUpload upload = documents.announce(BUSINESS, DocumentType.IDENTITY, "application/pdf", PDF.length);
        put(upload, PDF, "application/pdf");
        documents.cleanUp();
        assertThat(storage.size(upload.document().getUploadKey())).as("too early").isPresent();

        makeOld(upload);
        documents.cleanUp();
        assertThat(storage.size(upload.document().getUploadKey())).isEmpty();
        assertThat(applications.getOwn().documents()).isEmpty();
    }

    private void makeOld(AnnouncedUpload upload) {
        jdbc.sql("UPDATE provider_document SET created_at = now() - interval '2 hours' WHERE id = ?")
                .param(upload.document().getId()).update();
    }

    private UUID submitted() throws Exception {
        UUID application = saveAndUpload();
        applications.submitOwn();
        return application;
    }

    private UUID saveAndUpload() throws Exception {
        UUID application = save(false).application().getId();
        upload(DocumentType.IDENTITY);
        upload(DocumentType.BUSINESS_REGISTRATION);
        return application;
    }

    private ProviderApplicationService.Details save(boolean atSea) {
        users.registerCurrentUser(null, null, null);
        return applications.saveOwn(new Business("Djerba Kayak", "contact@example.test", "+21600000000",
                "Houmt Souk", "1234567A", "Trips", atSea));
    }

    private void upload(DocumentType type) throws Exception {
        upload(BUSINESS, type);
    }

    private void upload(ProviderApplication.Purpose purpose, DocumentType type) throws Exception {
        AnnouncedUpload upload = documents.announce(purpose, type, "application/pdf", PDF.length);
        assertThat(put(upload, PDF, "application/pdf")).isEqualTo(200);
        documents.complete(purpose, upload.document().getId());
    }

    private int put(AnnouncedUpload upload, byte[] content, String contentType) throws Exception {
        return http.send(HttpRequest.newBuilder(upload.upload().url()).header("Content-Type", contentType)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(Arrays.copyOf(content, content.length))).build(),
                HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private HttpResponse<byte[]> download(URI url) throws Exception {
        return http.send(HttpRequest.newBuilder(url).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private long version(UUID application) {
        return applications.get(application).application().getVersion();
    }

    private long rows(UUID application) {
        return jdbc.sql("SELECT count(*) FROM provider_document WHERE application_id = ?").param(application)
                .query(Long.class).single();
    }

    private long auditedBy(UUID actor, String action, UUID target) {
        return jdbc.sql("SELECT count(*) FROM audit_log WHERE actor_id = ? AND action = ? AND target_id = ?")
                .params(actor, action, target.toString()).query(Long.class).single();
    }

    private long events(String type, UUID provider) {
        return jdbc.sql("SELECT count(*) FROM outbox_event WHERE event_type = ? AND aggregate_id = ?")
                .params(type, provider.toString()).query(Long.class).single();
    }

    private static void signIn(UUID user) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject(user.toString())
                .claim("email", user + "@example.test").claim("email_verified", true).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
