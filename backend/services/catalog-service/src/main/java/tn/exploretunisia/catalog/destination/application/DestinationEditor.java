package tn.exploretunisia.catalog.destination.application;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.ActivityRepository;
import tn.exploretunisia.catalog.activity.adapter.out.persistence.SearchedNames;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.archive.adapter.in.web.dto.ArchivedResponse;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.AdminDestinationResponse;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.DestinationContent;
import tn.exploretunisia.catalog.destination.adapter.out.persistence.DestinationRepository;
import tn.exploretunisia.catalog.destination.domain.Destination;
import tn.exploretunisia.catalog.region.adapter.out.persistence.RegionRepository;
import tn.exploretunisia.catalog.shared.domain.CatalogDomainException;
import tn.exploretunisia.catalog.validity.domain.Validity;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** For the administrators. Nothing is deleted, because activities refer to it: it ends on a date instead. */
@Service
public class DestinationEditor {

    private static final String TARGET = "Destination";

    private final DestinationRepository destinations;
    private final RegionRepository regions;
    private final ActivityRepository activities;
    private final SearchedNames searched;
    private final AuditRecorder audit;
    private final Clock clock;

    public DestinationEditor(DestinationRepository destinations, RegionRepository regions, ActivityRepository activities,
                             SearchedNames searched, AuditRecorder audit, Clock clock) {
        this.destinations = destinations;
        this.regions = regions;
        this.activities = activities;
        this.searched = searched;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AdminDestinationResponse> list() {
        return destinations.findNotEnded(Validity.today(clock)).stream().map(this::view).toList();
    }

    @Transactional
    public AdminDestinationResponse create(String slug, DestinationContent content) {
        if (destinations.existsBySlug(slug)) {
            throw CatalogDomainException.addressTaken(slug);
        }
        Destination destination = Destination.create(slug);
        return save(destination, content, "DESTINATION_CREATED");
    }

    @Transactional
    public AdminDestinationResponse update(UUID id, long version, DestinationContent content) {
        Destination destination = destinations.findById(id).orElseThrow(() -> new ResourceNotFoundException(TARGET, id));
        if (destination.getVersion() != version) {
            throw new ObjectOptimisticLockingFailureException(Destination.class, id);
        }
        if (destination.getValidity().hasEnded(Validity.today(clock))) {
            throw CatalogDomainException.ended();
        }
        List<String> before = names(destination);
        AdminDestinationResponse saved = save(destination, content, "DESTINATION_CHANGED");
        if (!before.equals(names(destination))) {
            searched.destinationRenamed(id, before, names(destination));
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<ArchivedResponse> archive() {
        return destinations.findEnded(Validity.today(clock)).stream().map(ended -> new ArchivedResponse(ended.getId(), ended.getSlug(),
                ended.getNameFr(), ended.getNameAr(), ended.getNameEn(), ended.getValidity().getFrom(), ended.getValidity().getTo())).toList();
    }

    /** Only for the super administrator. Twice is refused, so that the log tells what happened. */
    @Transactional
    public void restore(UUID id, String reason) {
        Destination destination = destinations.findById(id).orElseThrow(() -> new ResourceNotFoundException(TARGET, id));
        if (!destination.getValidity().hasEnded(Validity.today(clock))) {
            throw CatalogDomainException.notEnded();
        }
        destination.restore();
        destinations.saveAndFlush(destination);
        audit.record("DESTINATION_RESTORED", TARGET, id, reason);
    }

    private AdminDestinationResponse save(Destination destination, DestinationContent content, String action) {
        // One that has ended stays where it was, but cannot be chosen again.
        if (!content.regionId().equals(destination.getRegionId()) && regions.findById(content.regionId())
                .filter(region -> !region.getValidity().hasEnded(Validity.today(clock))).isEmpty()) {
            throw CatalogDomainException.regionUnavailable();
        }
        destination.rename(content.nameFr(), content.nameAr(), content.nameEn());
        destination.describe(content.summaryFr(), content.summaryAr(), content.summaryEn());
        destination.locate(content.regionId(), content.governorate(), content.latitude(), content.longitude());
        destination.show(content.sortOrder(), content.validity(destination.getValidity(), Validity.today(clock)));
        Destination saved = destinations.saveAndFlush(destination);
        audit.record(action, TARGET, saved.getId(), saved.getSlug() + ", " + saved.getValidity());
        return view(saved);
    }

    private AdminDestinationResponse view(Destination destination) {
        return AdminDestinationResponse.from(destination, activities.countByDestinationIdAndStatus(destination.getId(), ActivityStatus.PUBLISHED));
    }

    private static List<String> names(Destination destination) {
        return List.of(destination.getNameFr(), destination.getNameAr(), destination.getNameEn());
    }
}
