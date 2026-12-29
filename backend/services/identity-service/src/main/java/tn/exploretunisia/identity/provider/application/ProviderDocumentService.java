package tn.exploretunisia.identity.provider.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;
import tn.exploretunisia.commons.security.CurrentPrincipal;
import tn.exploretunisia.commons.storage.FileScanner;
import tn.exploretunisia.commons.storage.FileSignature;
import tn.exploretunisia.commons.storage.PrivateStorage;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderApplicationRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderDocumentRepository;
import tn.exploretunisia.identity.provider.adapter.out.persistence.ProviderProfileRepository;
import tn.exploretunisia.identity.provider.domain.DocumentType;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;
import tn.exploretunisia.identity.provider.domain.ProviderDocument;
import tn.exploretunisia.identity.provider.domain.ProviderDomainException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Private documents. The browser uploads to a temporary place; the file is then copied where the
 * applicant cannot write, and the copy is checked. The storage is never called inside a transaction.
 *
 * <p>An upload link keeps working until it expires, so a file can still arrive after its document was
 * accepted or removed. A document therefore keeps its row until {@link #cleanUp} has emptied both places
 * once more.</p>
 */
@Service
public class ProviderDocumentService {

    private static final Logger log = LoggerFactory.getLogger(ProviderDocumentService.class);
    private static final Duration UPLOAD_VALIDITY = Duration.ofMinutes(5);
    private static final Duration DOWNLOAD_VALIDITY = Duration.ofMinutes(1);
    /** Well after the upload link stopped working, so nothing can arrive later. */
    private static final Duration UNFINISHED_AFTER = Duration.ofHours(1);
    private static final Duration KEPT_AFTER_REJECTION = Duration.ofDays(90);
    private static final int MAX_DOCUMENTS = 10;
    /** Includes removed documents until their cleanup, which limits how much one person can upload. */
    private static final int MAX_WITH_REMOVED = 40;

    public record AnnouncedUpload(ProviderDocument document, PrivateStorage.Upload upload, Instant expiresAt) {
    }

    public record DocumentLink(URI url, Instant expiresAt) {
    }

    private final ProviderProfileRepository providers;
    private final ProviderApplicationRepository applications;
    private final ProviderDocumentRepository documents;
    private final PrivateStorage storage;
    private final FileScanner scanner;
    private final CurrentPrincipal currentPrincipal;
    private final AuditRecorder audit;
    private final Clock clock;
    private final TransactionTemplate tx;

    public ProviderDocumentService(ProviderProfileRepository providers, ProviderApplicationRepository applications,
                                   ProviderDocumentRepository documents, PrivateStorage storage, FileScanner scanner,
                                   CurrentPrincipal currentPrincipal, AuditRecorder audit, Clock clock,
                                   PlatformTransactionManager transactions) {
        this.providers = providers;
        this.applications = applications;
        this.documents = documents;
        this.storage = storage;
        this.scanner = scanner;
        this.currentPrincipal = currentPrincipal;
        this.audit = audit;
        this.clock = clock;
        this.tx = new TransactionTemplate(transactions);
    }

    public AnnouncedUpload announce(ProviderApplication.Purpose purpose, DocumentType type, String contentType, long sizeBytes) {
        Instant now = Instant.now(clock);
        ProviderDocument document = tx.execute(status -> {
            ProviderApplication application = lockOwnEditable(purpose);
            application.requireAccepts(type);
            var all = documents.findByApplicationIdOrderByCreatedAt(application.getId());
            long kept = all.stream().filter(found -> found.getStatus() != ProviderDocument.Status.DELETING).count();
            if (kept >= MAX_DOCUMENTS || all.size() >= MAX_WITH_REMOVED) {
                throw new ProviderDomainException("TOO_MANY_DOCUMENTS",
                        "At most " + MAX_DOCUMENTS + " documents; remove one, or try again in an hour");
            }
            return documents.save(ProviderDocument.announce(application.getId(), type, contentType, sizeBytes, now));
        });
        return new AnnouncedUpload(document,
                storage.allowUpload(document.getUploadKey(), contentType, sizeBytes, UPLOAD_VALIDITY),
                now.plus(UPLOAD_VALIDITY));
    }

    public ProviderDocument complete(ProviderApplication.Purpose purpose, UUID documentId) {
        ProviderDocument document = tx.execute(status -> {
            ProviderDocument own = requireOwn(purpose, documentId);
            own.startCheck();
            return documents.save(own);
        });
        boolean valid;
        try {
            valid = copyAndCheck(document);
        } catch (RuntimeException ex) {
            // Not arrived, or the storage is down: the applicant may try again.
            tx.executeWithoutResult(status -> documents.findById(documentId).ifPresent(ProviderDocument::uploadNotFound));
            throw ex;
        }
        if (!valid) {
            tx.executeWithoutResult(status -> documents.findById(documentId).ifPresent(ProviderDocument::refuse));
            removeFilesQuietly(document);
            throw new ProviderDomainException("INVALID_DOCUMENT", "The file is not the announced PDF, JPEG or PNG");
        }
        ProviderDocument ready = tx.execute(status -> {
            ProviderDocument checked = requireOwn(purpose, documentId);
            checked.accept();
            return documents.save(checked);
        });
        quietly(document, () -> storage.delete(document.getUploadKey()));
        return ready;
    }

    private boolean copyAndCheck(ProviderDocument document) {
        OptionalLong uploaded = storage.size(document.getUploadKey());
        if (uploaded.isEmpty()) {
            throw new ProviderDomainException("UPLOAD_MISSING", "The file has not arrived yet");
        }
        // The size is compared before copying, so a huge file is never duplicated.
        if (uploaded.getAsLong() != document.getSizeBytes()) {
            return false;
        }
        storage.copy(document.getUploadKey(), document.getObjectKey());
        return storage.size(document.getObjectKey()).orElse(0) == document.getSizeBytes()
                && FileSignature.matches(document.getContentType(),
                storage.firstBytes(document.getObjectKey(), FileSignature.LENGTH))
                && isHarmless(document.getObjectKey());
    }

    /** The copy, which the applicant cannot change any more. */
    private boolean isHarmless(String key) {
        try (InputStream file = storage.open(key)) {
            return scanner.isHarmless(file);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public void delete(ProviderApplication.Purpose purpose, UUID documentId) {
        ProviderDocument document = tx.execute(status -> {
            ProviderDocument own = requireOwn(purpose, documentId);
            own.startDeletion();
            return own;
        });
        removeFilesQuietly(document);
    }

    /** For staff. Every opening is written to the audit log before the link exists. */
    public DocumentLink open(UUID applicationId, UUID documentId) {
        ProviderDocument document = tx.execute(status -> {
            ProviderDocument found = documents.findById(documentId)
                    .filter(candidate -> candidate.getApplicationId().equals(applicationId) && candidate.isReady())
                    .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
            audit.record("PROVIDER_DOCUMENT_OPENED", "ProviderDocument", documentId, found.getType().name());
            return found;
        });
        String extension = document.getContentType().substring(document.getContentType().indexOf('/') + 1);
        return new DocumentLink(storage.allowDownload(document.getObjectKey(),
                document.getType().name().toLowerCase() + "." + extension, DOWNLOAD_VALIDITY),
                Instant.now(clock).plus(DOWNLOAD_VALIDITY));
    }

    @Scheduled(fixedDelayString = "${etx.storage.cleanup-interval:PT15M}", initialDelayString = "PT1M")
    public void cleanUp() {
        Instant now = Instant.now(clock);
        for (ProviderDocument document : documents.toCleanUp(now.minus(UNFINISHED_AFTER), Limit.of(100))) {
            if (document.isReady()) {
                quietly(document, () -> {
                    storage.delete(document.getUploadKey());
                    tx.executeWithoutResult(status ->
                            documents.findById(document.getId()).ifPresent(ProviderDocument::uploadRemoved));
                });
            } else if (giveUp(document)) {
                removeQuietly(document);
            }
        }
        for (UUID application : applications.rejectedWithDocumentsBefore(now.minus(KEPT_AFTER_REJECTION))) {
            documents.findByApplicationIdOrderByCreatedAt(application).forEach(this::removeQuietly);
        }
    }

    /** For good. Fails when a file could not be removed, so that the caller tries again. */
    public void removeAllOf(UUID user) {
        for (UUID application : applications.idsOf(user)) {
            for (ProviderDocument document : documents.findByApplicationIdOrderByCreatedAt(application)) {
                removeFiles(document);
                documents.deleteById(document.getId());
            }
        }
    }

    /** The person was warned. Nothing happens when they came back since the list was read. */
    void removeOfDraft(UUID applicationId, Instant untouchedSince) {
        List<ProviderDocument> forgotten = tx.execute(status -> {
            if (applications.lock(applicationId).filter(application -> application.isUntouchedSince(untouchedSince)).isEmpty()) {
                return List.of();
            }
            List<ProviderDocument> all = documents.findByApplicationIdOrderByCreatedAt(applicationId);
            if (all.stream().anyMatch(document -> document.getCreatedAt().isAfter(untouchedSince))) {
                return List.of();
            }
            all.forEach(ProviderDocument::giveUp);
            return all;
        });
        forgotten.forEach(this::removeQuietly);
    }

    /** False when the applicant finished this document since the list was read. */
    private boolean giveUp(ProviderDocument unfinished) {
        return Boolean.TRUE.equals(tx.execute(status -> {
            applications.lock(unfinished.getApplicationId());
            return documents.findById(unfinished.getId()).filter(document -> !document.isReady()).map(document -> {
                document.giveUp();
                return true;
            }).orElse(false);
        }));
    }

    /** The files go first: if that fails, the row stays and the next cleanup finds it again. */
    private void removeQuietly(ProviderDocument document) {
        quietly(document, () -> {
            removeFiles(document);
            documents.deleteById(document.getId());
        });
    }

    /** At once, because these are personal data. The row stays for the cleanup. */
    private void removeFilesQuietly(ProviderDocument document) {
        quietly(document, () -> removeFiles(document));
    }

    private void removeFiles(ProviderDocument document) {
        storage.delete(document.getUploadKey());
        storage.delete(document.getObjectKey());
    }

    private static void quietly(ProviderDocument document, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException ex) {
            log.warn("The files of document {} could not be removed; will retry", document.getId(), ex);
        }
    }

    private ProviderDocument requireOwn(ProviderApplication.Purpose purpose, UUID documentId) {
        ProviderApplication application = lockOwnEditable(purpose);
        return documents.findById(documentId)
                .filter(document -> document.getApplicationId().equals(application.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Document", documentId));
    }

    private ProviderApplication lockOwnEditable(ProviderApplication.Purpose purpose) {
        UUID user = currentPrincipal.userId();
        ProviderApplication application = providers.findByUserProfileKeycloakUserId(user)
                .flatMap(provider -> applications.findFirstByProviderIdAndPurposeOrderByCreatedAtDesc(provider.getId(), purpose))
                .flatMap(latest -> applications.lock(latest.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("ProviderApplication", user));
        application.requireEditable();
        return application;
    }
}
