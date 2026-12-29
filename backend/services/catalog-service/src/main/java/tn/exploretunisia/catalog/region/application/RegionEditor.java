package tn.exploretunisia.catalog.region.application;

import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.archive.adapter.in.web.dto.ArchivedResponse;
import tn.exploretunisia.catalog.region.adapter.in.web.dto.AdminRegionResponse;
import tn.exploretunisia.catalog.region.adapter.in.web.dto.RegionContent;
import tn.exploretunisia.catalog.region.adapter.out.persistence.RegionRepository;
import tn.exploretunisia.catalog.region.domain.Region;
import tn.exploretunisia.catalog.shared.domain.CatalogDomainException;
import tn.exploretunisia.catalog.validity.domain.Validity;
import tn.exploretunisia.commons.audit.AuditRecorder;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** For the administrators. Nothing is deleted, because destinations refer to it: it ends on a date instead. */
@Service
public class RegionEditor {

    private static final String TARGET = "Region";

    private final RegionRepository regions;
    private final AuditRecorder audit;
    private final Clock clock;

    public RegionEditor(RegionRepository regions, AuditRecorder audit, Clock clock) {
        this.regions = regions;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AdminRegionResponse> list() {
        return regions.findNotEnded(Validity.today(clock)).stream().map(this::view).toList();
    }

    @Transactional
    public AdminRegionResponse create(String slug, RegionContent content) {
        if (regions.existsBySlug(slug)) {
            throw CatalogDomainException.addressTaken(slug);
        }
        Region region = Region.create(slug);
        return save(region, content, "REGION_CREATED");
    }

    @Transactional
    public AdminRegionResponse update(UUID id, long version, RegionContent content) {
        Region region = regions.findById(id).orElseThrow(() -> new ResourceNotFoundException(TARGET, id));
        if (region.getVersion() != version) {
            throw new ObjectOptimisticLockingFailureException(Region.class, id);
        }
        if (region.getValidity().hasEnded(Validity.today(clock))) {
            throw CatalogDomainException.ended();
        }
        return save(region, content, "REGION_CHANGED");
    }

    @Transactional(readOnly = true)
    public List<ArchivedResponse> archive() {
        return regions.findEnded(Validity.today(clock)).stream().map(ended -> new ArchivedResponse(ended.getId(), ended.getSlug(),
                ended.getNameFr(), ended.getNameAr(), ended.getNameEn(), ended.getValidity().getFrom(), ended.getValidity().getTo())).toList();
    }

    /** Only for the super administrator. Twice is refused, so that the log tells what happened. */
    @Transactional
    public void restore(UUID id, String reason) {
        Region region = regions.findById(id).orElseThrow(() -> new ResourceNotFoundException(TARGET, id));
        if (!region.getValidity().hasEnded(Validity.today(clock))) {
            throw CatalogDomainException.notEnded();
        }
        region.restore();
        regions.saveAndFlush(region);
        audit.record("REGION_RESTORED", TARGET, id, reason);
    }

    private AdminRegionResponse save(Region region, RegionContent content, String action) {
        region.rename(content.nameFr(), content.nameAr(), content.nameEn());
        region.describe(content.summaryFr(), content.summaryAr(), content.summaryEn());
        region.show(content.sortOrder(), content.validity(region.getValidity(), Validity.today(clock)));
        Region saved = regions.saveAndFlush(region);
        audit.record(action, TARGET, saved.getId(), saved.getSlug() + ", " + saved.getValidity());
        return view(saved);
    }

    private AdminRegionResponse view(Region region) {
        return AdminRegionResponse.from(region, region.getValidity().isCurrent(Validity.today(clock)) && regions.findWithActivities().contains(region.getId()));
    }
}
