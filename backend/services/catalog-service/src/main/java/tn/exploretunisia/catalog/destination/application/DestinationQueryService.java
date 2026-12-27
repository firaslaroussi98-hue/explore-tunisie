package tn.exploretunisia.catalog.destination.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.destination.domain.Destination;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.DestinationResponse;
import tn.exploretunisia.catalog.destination.adapter.out.persistence.DestinationRepository;
import tn.exploretunisia.catalog.validity.domain.Validity;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.time.Clock;
import java.util.List;

@Service
public class DestinationQueryService {

    private final DestinationRepository destinations;
    private final Clock clock;

    public DestinationQueryService(DestinationRepository destinations, Clock clock) {
        this.destinations = destinations;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<DestinationResponse> listActive() {
        return destinations.findCurrent(Validity.today(clock)).stream().map(DestinationResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DestinationResponse getBySlug(String slug) {
        return destinations.findBySlug(slug)
                .filter(destination -> destination.getValidity().isCurrent(Validity.today(clock)))
                .map(DestinationResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Destination", slug));
    }
}
