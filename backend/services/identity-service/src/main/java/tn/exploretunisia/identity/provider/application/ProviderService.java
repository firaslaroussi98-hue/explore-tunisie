package tn.exploretunisia.identity.provider.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderVerificationRepository;
import tn.exploretunisia.identity.provider.domain.ProviderDomainException;
import tn.exploretunisia.identity.provider.domain.ProviderProfile;
import tn.exploretunisia.identity.provider.domain.ProviderVerification;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.outbox.OutboxRecorder;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.identity.user.adapter.out.persistence.UserProfileRepository;
import tn.exploretunisia.identity.user.domain.UserProfile;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class ProviderService {

    static final long MAX_DOCUMENT_SIZE_BYTES = 10L * 1024 * 1024;
    static final Set<String> ALLOWED_DOCUMENT_TYPES =
            Set.of("application/pdf", "image/jpeg", "image/png");
    private static final String DOCUMENT_KEY_PREFIX = "provider-documents/";

    private static final String AGGREGATE_TYPE = "ProviderVerification";
    private static final String EVENT_VERIFIED = "provider.verified.v1";
    private static final String EVENT_REJECTED = "provider.verification.rejected.v1";

    private final UserProfileRepository userRepository;
    private final ProviderProfileRepository providerRepository;
    private final ProviderVerificationRepository verificationRepository;
    private final CurrentPrincipal currentPrincipal;
    private final OutboxRecorder outboxRecorder;
    private final AuditRecorder audit;
    private final Clock clock;

    public ProviderService(UserProfileRepository userRepository,
                           ProviderProfileRepository providerRepository,
                           ProviderVerificationRepository verificationRepository,
                           CurrentPrincipal currentPrincipal,
                           OutboxRecorder outboxRecorder,
                           AuditRecorder audit,
                           Clock clock) {
        this.userRepository = userRepository;
        this.providerRepository = providerRepository;
        this.verificationRepository = verificationRepository;
        this.currentPrincipal = currentPrincipal;
        this.outboxRecorder = outboxRecorder;
        this.audit = audit;
        this.clock = clock;
    }

    public ProviderProfile createProviderProfile(String businessName, String contactEmail,
                                                 String phone, String address, String sirenNumber) {
        UUID keycloakUserId = currentPrincipal.userId();
        UserProfile userProfile = userRepository.findByKeycloakUserId(keycloakUserId)
                .orElseThrow(() -> new ProviderDomainException("USER_PROFILE_REQUIRED",
                        "Register your user profile before creating a provider profile"));

        if (providerRepository.existsByUserProfileId(userProfile.getId())) {
            throw new ProviderDomainException("PROVIDER_EXISTS",
                    "Provider profile already exists for this user");
        }

        Instant now = Instant.now(clock);
        return providerRepository.save(ProviderProfile.create(
                userProfile, businessName, contactEmail, phone, address, sirenNumber, now));
    }

    @Transactional(readOnly = true)
    public ProviderProfile getProviderProfile(UUID id) {
        return providerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Provider", id));
    }

    @Transactional(readOnly = true)
    public ProviderProfile getCurrentProvider() {
        UUID keycloakUserId = currentPrincipal.userId();
        return providerRepository.findByUserProfileKeycloakUserId(keycloakUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Provider", keycloakUserId));
    }

    @Transactional(readOnly = true)
    public boolean isVerified(UUID providerProfileId) {
        return verificationRepository.existsByProviderProfileIdAndStatus(
                providerProfileId, ProviderVerification.VerificationStatus.VERIFIED);
    }

    public ProviderProfile updateCurrentProvider(String businessName, String contactEmail,
                                                 String phone, String address, String description) {
        Instant now = Instant.now(clock);
        ProviderProfile profile = getCurrentProvider();
        profile.updateProfile(businessName, contactEmail, phone, address, description, now);
        return providerRepository.save(profile);
    }

    public ProviderVerification submitVerification(String documentObjectKey, String mimeType, long sizeBytes) {
        ProviderProfile provider = getCurrentProvider();
        validateDocument(provider.getId(), documentObjectKey, mimeType, sizeBytes);

        if (verificationRepository.existsByProviderProfileIdAndStatus(
                provider.getId(), ProviderVerification.VerificationStatus.PENDING)) {
            throw new ProviderDomainException("VERIFICATION_PENDING",
                    "A verification submission is already pending");
        }

        Instant now = Instant.now(clock);
        return verificationRepository.save(ProviderVerification.create(
                provider.getId(), documentObjectKey, mimeType, sizeBytes, now));
    }

    @Transactional(readOnly = true)
    public List<ProviderVerification> getCurrentVerifications() {
        return verificationRepository.findByProviderProfileIdOrderBySubmittedAtDesc(getCurrentProvider().getId());
    }

    @Transactional(readOnly = true)
    public List<ProviderVerification> getPendingVerifications() {
        return verificationRepository.findByStatusOrderBySubmittedAtAsc(
                ProviderVerification.VerificationStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public ProviderVerification getVerification(UUID verificationId) {
        return verificationRepository.findById(verificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification", verificationId));
    }

    public ProviderVerification approveVerification(UUID verificationId, String reviewerComment) {
        ProviderVerification verification = getVerification(verificationId);
        Instant now = Instant.now(clock);
        verification.approve(reviewerComment, now);
        ProviderVerification saved = verificationRepository.save(verification);
        publishVerificationEvent(EVENT_VERIFIED, saved);
        audit.record("PROVIDER_APPROVED", AGGREGATE_TYPE, verificationId, null);
        return saved;
    }

    public ProviderVerification rejectVerification(UUID verificationId, String reviewerComment) {
        ProviderVerification verification = getVerification(verificationId);
        Instant now = Instant.now(clock);
        verification.reject(reviewerComment, now);
        ProviderVerification saved = verificationRepository.save(verification);
        publishVerificationEvent(EVENT_REJECTED, saved);
        audit.record("PROVIDER_REJECTED", AGGREGATE_TYPE, verificationId, null);
        return saved;
    }

    private void validateDocument(UUID providerId, String objectKey, String mimeType, long sizeBytes) {
        String expectedPrefix = DOCUMENT_KEY_PREFIX + providerId + "/";
        if (objectKey == null || !objectKey.startsWith(expectedPrefix)
                || objectKey.contains("..") || objectKey.startsWith("/")) {
            throw new ProviderDomainException("INVALID_DOCUMENT",
                    "Document key must belong to the provider's private folder");
        }
        if (mimeType == null || !ALLOWED_DOCUMENT_TYPES.contains(mimeType)) {
            throw new ProviderDomainException("INVALID_DOCUMENT",
                    "Unsupported document type: " + mimeType);
        }
        if (sizeBytes <= 0 || sizeBytes > MAX_DOCUMENT_SIZE_BYTES) {
            throw new ProviderDomainException("INVALID_DOCUMENT",
                    "Document size must be between 1 byte and 10 MiB");
        }
    }

    private void publishVerificationEvent(String eventType, ProviderVerification verification) {
        Map<String, Object> payload = Map.of(
                "providerProfileId", verification.getProviderProfileId().toString(),
                "verificationId", verification.getId().toString(),
                "status", verification.getStatus().name()
        );
        EventEnvelope<Map<String, Object>> envelope = new EventEnvelope<>(
                UUID.randomUUID(),
                eventType,
                1,
                Instant.now(clock),
                verification.getProviderProfileId().toString(),
                null,
                payload
        );
        outboxRecorder.record(AGGREGATE_TYPE, verification.getProviderProfileId().toString(), envelope);
    }
}
