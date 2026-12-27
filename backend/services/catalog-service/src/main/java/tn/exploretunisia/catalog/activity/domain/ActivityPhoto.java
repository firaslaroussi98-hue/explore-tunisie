package tn.exploretunisia.catalog.activity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import tn.exploretunisia.catalog.photo.domain.StoredPhoto;

import java.time.Instant;
import java.util.UUID;

/** A photo of an activity. Which version uses it is written in the version. */
@Entity
@Table(name = "activity_photo")
public class ActivityPhoto extends StoredPhoto {

    @Column(name = "activity_id", nullable = false, updatable = false)
    private UUID activityId;

    protected ActivityPhoto() {
        // for JPA
    }

    private ActivityPhoto(UUID activityId, String contentType, long sizeBytes, Instant now) {
        super(contentType, sizeBytes, now);
        this.activityId = activityId;
    }

    public static ActivityPhoto announce(UUID activityId, String contentType, long sizeBytes, Instant now) {
        return new ActivityPhoto(activityId, contentType, sizeBytes, now);
    }

    public UUID getActivityId() {
        return activityId;
    }
}
