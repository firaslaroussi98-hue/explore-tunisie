package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tn.exploretunisia.catalog.activity.domain.ActivityStatus;
import tn.exploretunisia.catalog.activity.domain.RevisionStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * One line of the lists of providers and staff. It shows the open version when there is one.
 *
 * @param openStatus missing when nothing is changing
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ActivityWorkSummary(UUID id, String providerName, ActivityStatus status, RevisionStatus openStatus,
                                  boolean published, String title, Integer durationMinutes, Long priceAmount,
                                  String priceCurrency, Instant submittedAt, PhotoResponse photo) {
}
