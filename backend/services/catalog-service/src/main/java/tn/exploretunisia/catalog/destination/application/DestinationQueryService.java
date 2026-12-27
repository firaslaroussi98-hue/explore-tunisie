package tn.exploretunisia.catalog.destination.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.destination.domain.Destination;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.DestinationPhotoResponse;
import tn.exploretunisia.catalog.destination.adapter.in.web.dto.DestinationResponse;
import tn.exploretunisia.catalog.destination.adapter.out.persistence.DestinationRepository;
import tn.exploretunisia.catalog.validity.domain.Validity;
import tn.exploretunisia.commons.error.ResourceNotFoundException;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class DestinationQueryService {

    private final DestinationRepository destinations;
    private final DestinationPhotos photos;
    private final Clock clock;

    public DestinationQueryService(DestinationRepository destinations, DestinationPhotos photos, Clock clock) {
        this.destinations = destinations;
        this.photos = photos;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<DestinationResponse> listActive() {
        List<Destination> current = destinations.findCurrent(Validity.today(clock));
        Map<UUID, List<DestinationPhotoResponse>> shown = photos.shown(current.stream().map(Destination::getId).toList());
        return current.stream().map(one -> DestinationResponse.from(one, shown.getOrDefault(one.getId(), List.of()))).toList();
    }

    @Transactional(readOnly = true)
    public DestinationResponse getBySlug(String slug) {
        return destinations.findBySlug(slug)
                .filter(destination -> destination.getValidity().isCurrent(Validity.today(clock)))
                .map(one -> DestinationResponse.from(one, photos.list(one.getId())))
                .orElseThrow(() -> new ResourceNotFoundException("Destination", slug));
    }
}
