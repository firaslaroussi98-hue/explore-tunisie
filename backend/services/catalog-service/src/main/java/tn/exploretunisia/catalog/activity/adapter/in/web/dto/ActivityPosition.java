package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One mark on the map.
 *
 * @param ofPlace true when the provider gave no meeting point: it is the middle of the destination
 */
@JsonInclude(JsonInclude.Include.NON_DEFAULT)
public record ActivityPosition(UUID id, BigDecimal latitude, BigDecimal longitude, boolean ofPlace) {
}
