package tn.exploretunisia.identity.provider.adapter.in.web.dto;

import tn.exploretunisia.identity.provider.application.ProviderApplicationService.Details;
import tn.exploretunisia.identity.provider.domain.DocumentType;
import tn.exploretunisia.identity.provider.domain.ProviderApplication;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** For the applicant and for staff. */
public record ApplicationResponse(
        UUID id,
        long version,
        ProviderApplication.Purpose purpose,
        ProviderApplication.Status status,
        boolean offersSeaActivities,
        Instant submittedAt,
        Instant decidedAt,
        String decisionReason,
        ProviderProfileResponse provider,
        Set<DocumentType> requiredDocuments,
        List<DocumentResponse> documents
) {
    public static ApplicationResponse from(Details details) {
        ProviderApplication application = details.application();
        return new ApplicationResponse(application.getId(), application.getVersion(), application.getPurpose(), application.getStatus(),
                application.isOffersSeaActivities(), application.getSubmittedAt(), application.getDecidedAt(),
                application.getDecisionReason(), ProviderProfileResponse.from(details.provider()),
                application.requiredDocuments(),
                details.documents().stream().map(DocumentResponse::from).toList());
    }
}
