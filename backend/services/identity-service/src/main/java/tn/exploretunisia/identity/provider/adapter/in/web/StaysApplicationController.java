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
import tn.exploretunisia.identity.provider.adapter.in.web.dto.UploadResponse;
import tn.exploretunisia.identity.provider.application.ProviderApplicationService;
import tn.exploretunisia.identity.provider.application.ProviderDocumentService;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/provider/stays-application")
@Tag(name = "Trips with nights", description = "How a provider sends the licence for trips with nights")
public class StaysApplicationController {

    private final ProviderApplicationService applications;
    private final ProviderDocumentService documents;

    public StaysApplicationController(ProviderApplicationService applications, ProviderDocumentService documents) {
        this.applications = applications;
        this.documents = documents;
    }

    @GetMapping
    @Operation(summary = "Get my latest request")
    public ApplicationResponse get() {
        return ApplicationResponse.from(applications.getStays());
    }

    @PutMapping
    @Operation(summary = "Start a request, or get the open one")
    public ApplicationResponse start() {
        return ApplicationResponse.from(applications.startStays());
    }

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Announce the licence and get an upload link valid for five minutes")
    public UploadResponse announce(@Valid @RequestBody AnnounceDocumentRequest request) {
        return UploadResponse.from(documents.announce(ProviderApplication.Purpose.STAYS, request.type(), request.contentType(),
                request.sizeBytes()));
    }

    @PostMapping("/documents/{documentId}/complete")
    @Operation(summary = "Check an uploaded document")
    public DocumentResponse complete(@PathVariable UUID documentId) {
        return DocumentResponse.from(documents.complete(ProviderApplication.Purpose.STAYS, documentId));
    }

    @DeleteMapping("/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a document from my draft")
    public void delete(@PathVariable UUID documentId) {
        documents.delete(ProviderApplication.Purpose.STAYS, documentId);
    }

    @PostMapping("/submit")
    @Operation(summary = "Send my request to the staff")
    public ApplicationResponse submit() {
        return ApplicationResponse.from(applications.submitStays());
    }
}
