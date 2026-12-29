package tn.exploretunisia.catalog.activity.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Activity aggregate root.
 *
 * <p>Its columns hold the approved version, for the search and for other services. What a provider is still
 * writing is in an {@link ActivityRevision} and reaches this object only through {@link #publish}.</p>
 *
 * <p>This is intentionally a rich domain model: lifecycle rules and value validation
 * live here, not in controllers. It is also the JPA persistence model (see
 * ADR-0003): a separate persistence entity would add a mapping layer with little
 * benefit for this aggregate, and entities are never exposed through the API.</p>
 */
@Entity
@Table(name = "activity")
public class Activity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "provider_id", nullable = false, updatable = false)
    private UUID providerId;

    @Column(name = "slug", nullable = false, unique = true)
    private String slug;

    @Column(name = "title")
    private String title;

    @Column(name = "summary")
    private String summary;

    @Column(name = "description", columnDefinition = "text")
    private String description;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "destination_id", nullable = false)
    private UUID destinationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ActivityStatus status;

    @Column(name = "duration_minutes", nullable = false)
    private int durationMinutes;

    /** Zero for an activity that ends on its day. */
    @Column(name = "nights", nullable = false)
    private int nights;

    @Column(name = "min_participants", nullable = false)
    private int minParticipants;

    @Column(name = "max_participants", nullable = false)
    private int maxParticipants;

    @Column(name = "price_amount", nullable = false)
    private long priceAmount;

    @Column(name = "price_currency", length = 3)
    private String priceCurrency;

    @Column(name = "meeting_point")
    private String meetingPoint;

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "cancellation_policy_code", length = 64)
    private String cancellationPolicyCode;

    @Column(name = "included_items", columnDefinition = "text")
    private String includedItems;

    @Column(name = "excluded_items", columnDefinition = "text")
    private String excludedItems;

    @Column(name = "requirements", columnDefinition = "text")
    private String requirements;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "activity_language", joinColumns = @JoinColumn(name = "activity_id"))
    @Column(name = "language", nullable = false, length = 8)
    @Enumerated(EnumType.STRING)
    @Fetch(FetchMode.SUBSELECT)
    private Set<LanguageCode> languages = new LinkedHashSet<>();

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "activity_tag", joinColumns = @JoinColumn(name = "activity_id"))
    @Column(name = "tag", nullable = false, length = 64)
    @Fetch(FetchMode.SUBSELECT)
    private Set<String> tags = new LinkedHashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    /** The approved version, which travelers see. Null until the first approval. */
    @Column(name = "live_revision_id")
    private UUID liveRevisionId;

    @Column(name = "search_titles", nullable = false)
    private String searchTitles = "";

    /** Every text in every language, and the names of its category and place. */
    @Column(name = "search_text", nullable = false)
    private String searchText = "";

    /** Grows with every change, also of the open revision: people decide about what they have read. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Activity() {
        // for JPA
    }

    public static Activity createDraft(UUID providerId, UUID categoryId, UUID destinationId, Instant now) {
        Activity activity = new Activity();
        activity.id = UUID.randomUUID();
        activity.providerId = Objects.requireNonNull(providerId);
        // Nobody has approved a title yet, and the slug is public.
        activity.slug = "draft-" + activity.id;
        activity.categoryId = Objects.requireNonNull(categoryId);
        activity.destinationId = Objects.requireNonNull(destinationId);
        activity.status = ActivityStatus.DRAFT;
        activity.createdAt = now;
        activity.updatedAt = now;
        return activity;
    }

    /** The open revision was changed. After a refusal the first version becomes a draft again. */
    public void edited(Instant now) {
        requireOpen();
        moveFirstVersionTo(ActivityStatus.DRAFT, now);
    }

    public void submitted(Instant now) {
        requireOpen();
        moveFirstVersionTo(ActivityStatus.PENDING_REVIEW, now);
    }

    public void withdrawn(Instant now) {
        moveFirstVersionTo(ActivityStatus.DRAFT, now);
    }

    public void rejected(Instant now) {
        moveFirstVersionTo(ActivityStatus.REJECTED, now);
    }

    /**
     * The only way a revision reaches travelers. It also ends a suspension.
     *
     * @param places names of its category and destination, so that the search finds them
     */
    public void publish(ActivityRevision approved, List<String> places, Instant now) {
        if (approved.getStatus() != RevisionStatus.APPROVED || !approved.getActivityId().equals(id)) {
            throw new IllegalArgumentException("Only an approved revision of this activity can be published");
        }
        if (status != ActivityStatus.PUBLISHED) {
            transitionTo(ActivityStatus.PUBLISHED);
        }
        ActivityContent content = approved.getContent();
        ActivityText original = content.original();
        this.title = original.title();
        this.summary = original.summary();
        this.description = original.description();
        this.meetingPoint = original.meetingPoint();
        this.includedItems = original.included();
        this.excludedItems = original.excluded();
        this.requirements = original.requirements();
        this.categoryId = content.categoryId();
        this.destinationId = content.destinationId();
        this.durationMinutes = content.durationMinutes();
        this.nights = content.nights();
        this.minParticipants = content.minParticipants();
        this.maxParticipants = content.maxParticipants();
        this.priceAmount = content.priceAmount();
        this.priceCurrency = ActivityContent.CURRENCY;
        this.latitude = content.latitude();
        this.longitude = content.longitude();
        this.cancellationPolicyCode = content.cancellationPolicy().name();
        this.languages = new LinkedHashSet<>(content.languages());
        this.tags = new LinkedHashSet<>(content.tags());
        this.searchTitles = content.titles();
        this.searchText = content.searchText() + "\n" + String.join("\n", places);
        this.liveRevisionId = approved.getId();
        // The first date stays: a small correction must not move an activity to the top of the list.
        if (publishedAt == null) {
            slug = slugOf(title);
            publishedAt = now;
        }
        this.updatedAt = now;
    }

    public void suspend(Instant now) {
        requireStatus(ActivityStatus.PUBLISHED, ActivityStatus.SUSPENDED);
        transitionTo(ActivityStatus.SUSPENDED);
        this.updatedAt = now;
    }

    /** Back online as it was. */
    public void reinstate(Instant now) {
        requireStatus(ActivityStatus.SUSPENDED, ActivityStatus.PUBLISHED);
        transitionTo(ActivityStatus.PUBLISHED);
        this.updatedAt = now;
    }

    public void archive(Instant now) {
        transitionTo(ActivityStatus.ARCHIVED);
        this.updatedAt = now;
    }

    /** Was public at least once, so other services know it. */
    public boolean wasPublished() {
        return liveRevisionId != null;
    }

    public void requireOpen() {
        if (status == ActivityStatus.ARCHIVED) {
            throw new ActivityDomainException("ACTIVITY_ARCHIVED", "An archived activity can no longer change");
        }
    }

    /** Once an activity was public, a change under review no longer touches its own status. */
    private void moveFirstVersionTo(ActivityStatus target, Instant now) {
        if (!wasPublished() && status != target) {
            transitionTo(target);
        }
        this.updatedAt = now;
    }

    private void requireStatus(ActivityStatus expected, ActivityStatus target) {
        if (status != expected) {
            throw ActivityDomainException.illegalTransition(status, target);
        }
    }

    private void transitionTo(ActivityStatus target) {
        if (!status.canTransitionTo(target)) {
            throw ActivityDomainException.illegalTransition(status, target);
        }
        this.status = target;
    }

    /** Readable when the title has Latin letters; the random end keeps it unique. */
    private static String slugOf(String title) {
        String readable = Normalizer.normalize(title, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").strip().replace(' ', '-');
        readable = readable.length() > 60 ? readable.substring(0, 60).replaceAll("-+$", "") : readable;
        return (readable.isEmpty() ? "activity" : readable) + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    public UUID getId() {
        return id;
    }

    public UUID getProviderId() {
        return providerId;
    }

    public String getSlug() {
        return slug;
    }

    public String getTitle() {
        return title;
    }

    public String getSummary() {
        return summary;
    }

    public String getDescription() {
        return description;
    }

    public UUID getCategoryId() {
        return categoryId;
    }

    public UUID getDestinationId() {
        return destinationId;
    }

    public ActivityStatus getStatus() {
        return status;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    /** Also for what lasts a day or longer and was published before trips had nights. */
    public boolean needsLicence() {
        return nights > 0 || durationMinutes >= ActivityContent.DAY;
    }

    public int getNights() {
        return nights;
    }

    public int getMinParticipants() {
        return minParticipants;
    }

    public int getMaxParticipants() {
        return maxParticipants;
    }

    public long getPriceAmount() {
        return priceAmount;
    }

    public String getPriceCurrency() {
        return priceCurrency;
    }

    public String getMeetingPoint() {
        return meetingPoint;
    }

    public BigDecimal getLatitude() {
        return latitude;
    }

    public BigDecimal getLongitude() {
        return longitude;
    }

    public String getCancellationPolicyCode() {
        return cancellationPolicyCode;
    }

    public String getIncludedItems() {
        return includedItems;
    }

    public String getExcludedItems() {
        return excludedItems;
    }

    public String getRequirements() {
        return requirements;
    }

    /** A copy: loads the lazy collection now, so it can be read after the transaction. */
    public Set<LanguageCode> getLanguages() {
        return Set.copyOf(languages);
    }

    public Set<String> getTags() {
        return Set.copyOf(tags);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public UUID getLiveRevisionId() {
        return liveRevisionId;
    }

    public long getVersion() {
        return version;
    }
}
