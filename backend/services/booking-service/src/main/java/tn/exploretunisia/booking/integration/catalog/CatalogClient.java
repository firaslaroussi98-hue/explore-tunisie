package tn.exploretunisia.booking.integration.catalog;

import java.util.UUID;

/**
 * Outbound port to the catalog service. Implemented by an HTTP adapter; mocked in unit
 * tests so scheduling logic can be tested without a running catalog service.
 */
public interface CatalogClient {

    /**
     * @return the published activity snapshot
     * @throws ActivityNotAvailableException when the activity does not exist or is not published
     * @throws CatalogUnavailableException   when the catalog service cannot be reached
     */
    ActivitySnapshot fetchPublishedActivity(UUID activityId);
}
