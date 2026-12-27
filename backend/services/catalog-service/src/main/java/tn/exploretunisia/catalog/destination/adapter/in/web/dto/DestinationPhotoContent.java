package tn.exploretunisia.catalog.destination.adapter.in.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tn.exploretunisia.catalog.destination.domain.PhotoCredit;
import tn.exploretunisia.catalog.shared.web.Patterns;

/** What is written about a photo. The addresses become links on a public page, so only https. */
public record DestinationPhotoContent(
        @NotBlank @Size(max = 250) @Pattern(regexp = Patterns.ONE_LINE) String altFr,
        @NotBlank @Size(max = 250) @Pattern(regexp = Patterns.ONE_LINE) String altAr,
        @NotBlank @Size(max = 250) @Pattern(regexp = Patterns.ONE_LINE) String altEn,
        @NotBlank @Size(max = 200) @Pattern(regexp = Patterns.ONE_LINE) String author,
        @NotBlank @Size(max = 100) @Pattern(regexp = Patterns.ONE_LINE) String licence,
        @Size(max = 500) @Pattern(regexp = Patterns.LINK) String licenceUrl,
        @Size(max = 500) @Pattern(regexp = Patterns.LINK) String sourceUrl,
        @NotNull @Min(0) @Max(1000) Integer sortOrder
) {

    public PhotoCredit credit() {
        return new PhotoCredit(altFr.strip(), altAr.strip(), altEn.strip(), author.strip(), licence.strip(), blankToNull(licenceUrl), blankToNull(sourceUrl));
    }

    private static String blankToNull(String link) {
        return link == null || link.isBlank() ? null : link;
    }
}
