-- Copy of the ratings that review-service announces, for search results and activity pages. review-service
-- stays the owner; the words of a review are never here.
CREATE TABLE review_copy (
    review_id   UUID PRIMARY KEY,
    activity_id UUID     NOT NULL,
    -- Empty once the traveler deleted the review.
    rating      SMALLINT CHECK (rating BETWEEN 1 AND 5),
    visible     BOOLEAN  NOT NULL,
    version     BIGINT   NOT NULL,
    CHECK (NOT visible OR rating IS NOT NULL)
);

CREATE INDEX idx_review_copy_activity ON review_copy (activity_id) WHERE visible;
