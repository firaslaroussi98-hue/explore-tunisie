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
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Activity aggregate root.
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

    @Column(name = "title", nullable = false)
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

    @Column(name = "min_participants", nullable = false)
    private int minParticipants;

    @Column(name = "max_participants", nullable = false)
    private int maxParticipants;

    @Column(name = "price_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceAmount;

    @Column(name = "price_currency", nullable = false, length = 3)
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

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Activity() {
        // for JPA
    }

    private Activity(UUID id, UUID providerId, String slug, UUID categoryId, UUID destinationId, Instant now) {
        this.id = Objects.requireNonNull(id);
        this.providerId = Objects.requireNonNull(providerId);
        this.slug = requireSlug(slug);
        this.categoryId = Objects.requireNonNull(categoryId);
        this.destinationId = Objects.requireNonNull(destinationId);
        this.status = ActivityStatus.DRAFT;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public static Activity createDraft(UUID providerId, String slug, UUID categoryId, UUID destinationId, Instant now) {
        return new Activity(UUID.randomUUID(), providerId, slug, categoryId, destinationId, now);
    }

    /** Applies editable details. Does not change lifecycle status. */
    public void updateDetails(String title, String summary, String description, int durationMinutes,
                              int minParticipants, int maxParticipants, BigDecimal priceAmount, String priceCurrency,
                              String meetingPoint, BigDecimal latitude, BigDecimal longitude,
                              String cancellationPolicyCode, String includedItems, String excludedItems,
                              String requirements, Set<LanguageCode> languages, Set<String> tags, Instant now) {
        this.title = requireText(title, "title");
        this.summary = summary;
        this.description = description;
        if (durationMinutes <= 0) {
            throw ActivityDomainException.invalid("durationMinutes must be positive");
        }
        if (minParticipants <= 0) {
            throw ActivityDomainException.invalid("minParticipants must be positive");
        }
        if (maxParticipants < minParticipants) {
            throw ActivityDomainException.invalid("maxParticipants must be >= minParticipants");
        }
        this.durationMinutes = durationMinutes;
        this.minParticipants = minParticipants;
        this.maxParticipants = maxParticipants;
        this.priceAmount = requirePrice(priceAmount);
        this.priceCurrency = requireCurrency(priceCurrency);
        this.meetingPoint = meetingPoint;
        this.latitude = latitude;
        this.longitude = longitude;
        this.cancellationPolicyCode = cancellationPolicyCode;
        this.includedItems = includedItems;
        this.excludedItems = excludedItems;
        this.requirements = requirements;
        this.languages = languages == null ? new LinkedHashSet<>() : new LinkedHashSet<>(languages);
        this.tags = tags == null ? new LinkedHashSet<>() : new LinkedHashSet<>(tags);
        this.updatedAt = now;
    }

    public void submitForReview(Instant now) {
        transitionTo(ActivityStatus.PENDING_REVIEW, now);
    }

    public void publish(Instant now) {
        if (!isReadyForPublication()) {
            throw ActivityDomainException.invalid("Activity is missing required fields for publication");
        }
        transitionTo(ActivityStatus.PUBLISHED, now);
        this.publishedAt = now;
    }

    public void reject(Instant now) {
        transitionTo(ActivityStatus.REJECTED, now);
    }

    public void suspend(Instant now) {
        transitionTo(ActivityStatus.SUSPENDED, now);
    }

    public void archive(Instant now) {
        transitionTo(ActivityStatus.ARCHIVED, now);
    }

    private void transitionTo(ActivityStatus target, Instant now) {
        if (!this.status.canTransitionTo(target)) {
            throw ActivityDomainException.illegalTransition(this.status, target);
        }
        this.status = target;
        this.updatedAt = now;
    }

    private boolean isReadyForPublication() {
        return title != null && !title.isBlank()
                && priceAmount != null && priceAmount.signum() > 0
                && priceCurrency != null
                && !languages.isEmpty();
    }

    public void moveToCategory(UUID categoryId) {
        this.categoryId = Objects.requireNonNull(categoryId);
    }

    public void moveToDestination(UUID destinationId) {
        this.destinationId = Objects.requireNonNull(destinationId);
    }

    private static String requireSlug(String slug) {
        if (slug == null || !slug.matches("[a-z0-9]+(?:-[a-z0-9]+)*")) {
            throw ActivityDomainException.invalid(
                    "slug must be lowercase alphanumeric words separated by hyphens");
        }
        return slug;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw ActivityDomainException.invalid(field + " is required");
        }
        return value;
    }

    private static BigDecimal requirePrice(BigDecimal price) {
        if (price == null || price.signum() <= 0) {
            throw ActivityDomainException.invalid("price must be greater than zero");
        }
        return price.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private static String requireCurrency(String currency) {
        if (currency == null || !currency.matches("[A-Z]{3}")) {
            throw ActivityDomainException.invalid("currency must be a 3-letter ISO code");
        }
        return currency;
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

    public int getMinParticipants() {
        return minParticipants;
    }

    public int getMaxParticipants() {
        return maxParticipants;
    }

    public BigDecimal getPriceAmount() {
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

    public Set<LanguageCode> getLanguages() {
        return languages;
    }

    public Set<String> getTags() {
        return tags;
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

    public long getVersion() {
        return version;
    }
}
