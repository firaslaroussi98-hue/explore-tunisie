package tn.exploretunisia.identity.provider.adapter.in.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.AnnounceDocumentRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.ApplicationResponse;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.DocumentResponse;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.SaveApplicationRequest;
import tn.exploretunisia.identity.provider.adapter.in.web.dto.UploadResponse;
import tn.exploretunisia.identity.provider.application.ProviderApplicationService;
import tn.exploretunisia.identity.provider.application.ProviderDocumentService;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;
import tn.exploretunisia.identity.user.application.UserService;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/me/provider-application")
@Tag(name = "Provider application", description = "How a signed-in person asks to become a provider")
public class ProviderApplicationController {

    private final ProviderApplicationService applications;
    private final ProviderDocumentService documents;
    private final UserService users;

    public ProviderApplicationController(ProviderApplicationService applications, ProviderDocumentService documents,
                                         UserService users) {
        this.applications = applications;
        this.documents = documents;
        this.users = users;
    }

    @GetMapping
    @Operation(summary = "Get my latest application")
    public ApplicationResponse get() {
        return ApplicationResponse.from(applications.getOwn());
    }

    @PutMapping
    @Operation(summary = "Create or change my draft")
    public ApplicationResponse save(@Valid @RequestBody SaveApplicationRequest request) {
        // Before the transaction: it may write the profile that the transaction then holds.
        users.registerCurrentUser(null, null, null);
        return ApplicationResponse.from(applications.saveOwn(request.toBusiness()));
    }

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Announce a document and get an upload link valid for five minutes")
    public UploadResponse announce(@Valid @RequestBody AnnounceDocumentRequest request) {
        return UploadResponse.from(documents.announce(ProviderApplication.Purpose.BUSINESS, request.type(), request.contentType(), request.sizeBytes()));
    }

    @PostMapping("/documents/{documentId}/complete")
    @Operation(summary = "Check an uploaded document")
    public DocumentResponse complete(@PathVariable UUID documentId) {
        return DocumentResponse.from(documents.complete(ProviderApplication.Purpose.BUSINESS, documentId));
    }

    @DeleteMapping("/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a document from my draft")
    public void delete(@PathVariable UUID documentId) {
        documents.delete(ProviderApplication.Purpose.BUSINESS, documentId);
    }

    @PostMapping("/submit")
    @Operation(summary = "Send my application to the staff")
    public ApplicationResponse submit() {
        return ApplicationResponse.from(applications.submitOwn());
    }
}
