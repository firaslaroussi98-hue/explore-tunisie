package tn.exploretunisia.booking.integration.catalog;

import tn.exploretunisia.commons.error.DomainException;

import java.util.UUID;

public class CatalogUnavailableException extends DomainException {

    public CatalogUnavailableException(UUID activityId, Throwable cause) {
        super("CATALOG_UNAVAILABLE", "Catalog service is unavailable while looking up activity " + activityId, cause);
    }
}
