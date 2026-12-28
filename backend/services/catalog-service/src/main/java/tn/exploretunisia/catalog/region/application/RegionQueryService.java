package tn.exploretunisia.catalog.region.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.region.adapter.in.web.dto.RegionResponse;
import tn.exploretunisia.catalog.region.adapter.out.persistence.RegionRepository;
import tn.exploretunisia.catalog.validity.domain.Validity;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** What travelers see: never an empty region. */
@Service
public class RegionQueryService {

    private final RegionRepository regions;
    private final Clock clock;

    public RegionQueryService(RegionRepository regions, Clock clock) {
        this.regions = regions;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<RegionResponse> listActive() {
        Set<UUID> filled = regions.findWithActivities();
        return regions.findCurrent(Validity.today(clock)).stream().filter(region -> filled.contains(region.getId()))
                .map(RegionResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RegionResponse getBySlug(String slug) {
        return listActive().stream().filter(region -> region.slug().equals(slug)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Region", slug));
    }
}
