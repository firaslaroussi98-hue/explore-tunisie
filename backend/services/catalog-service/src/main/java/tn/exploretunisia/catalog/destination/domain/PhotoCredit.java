package tn.exploretunisia.catalog.destination.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * What must be said with a photo.
 *
 * @param altFr      what it shows, for who cannot see it
 * @param licence    such as "CC BY-SA 4.0", or "© Explore Tunisia"
 * @param licenceUrl empty when there is no public licence
 * @param sourceUrl  where it was published; empty for our own
 */
@Embeddable
public record PhotoCredit(
        @Column(name = "alt_fr", nullable = false) String altFr,
        @Column(name = "alt_ar", nullable = false) String altAr,
        @Column(name = "alt_en", nullable = false) String altEn,
        @Column(name = "author", nullable = false) String author,
        @Column(name = "licence", nullable = false) String licence,
        @Column(name = "licence_url") String licenceUrl,
        @Column(name = "source_url") String sourceUrl) {
}
