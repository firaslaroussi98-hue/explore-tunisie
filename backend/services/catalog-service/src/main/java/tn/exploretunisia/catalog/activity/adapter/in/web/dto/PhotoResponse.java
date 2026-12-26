package tn.exploretunisia.catalog.activity.adapter.in.web.dto;

import java.util.UUID;

/** Addresses of resized copies, without the data a camera adds. The original has no address. */
public record PhotoResponse(UUID id, String small, String medium, String large) {
}
