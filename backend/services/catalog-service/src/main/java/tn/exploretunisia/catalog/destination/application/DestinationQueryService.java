package tn.exploretunisia.catalog.destination.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.destination.domain.Destination;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.DestinationResponse;
import tn.exploretunisia.catalog.destination.adapter.out.persistence.DestinationRepository;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.util.List;

@Service
public class DestinationQueryService {

    private final DestinationRepository destinations;

    public DestinationQueryService(DestinationRepository destinations) {
        this.destinations = destinations;
    }

    @Transactional(readOnly = true)
    public List<DestinationResponse> listActive() {
        return destinations.findByActiveTrueOrderBySortOrderAscNameEnAsc().stream().map(DestinationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DestinationResponse getBySlug(String slug) {
        return destinations.findBySlug(slug)
                .filter(Destination::isActive)
                .map(DestinationResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Destination", slug));
    }
}
