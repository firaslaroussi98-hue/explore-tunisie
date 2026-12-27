package tn.exploretunisia.catalog.rating.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.exploretunisia.catalog.rating.adapter.out.persistence.ReviewCopies;
import tn.exploretunisia.commons.event.ProcessedEvents;

import java.util.UUID;

/** Ratings as review-service last announced them. */
@Service
public class RatingDirectory {

    private final ReviewCopies reviews;
    private final ProcessedEvents processed;

    public RatingDirectory(ReviewCopies reviews, ProcessedEvents processed) {
        this.reviews = reviews;
        this.processed = processed;
    }

    @Transactional
    public void reviewChanged(UUID eventId, UUID reviewId, long version, UUID activityId, Integer rating, boolean visible) {
        if (processed.isNew(eventId)) {
            reviews.saveUnlessOlder(reviewId, version, activityId, rating, visible);
        }
    }
}
