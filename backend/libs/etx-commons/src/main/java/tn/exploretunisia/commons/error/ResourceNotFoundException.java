package tn.exploretunisia.commons.error;

import java.util.Locale;

/**
 * The resource does not exist, or it belongs to someone else. Both cases look identical to
 * the caller so that identifiers cannot be probed.
 */
public class ResourceNotFoundException extends DomainException {

    public ResourceNotFoundException(String resource, Object id) {
        super(resource.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT) + "_NOT_FOUND",
                resource + " not found: " + id);
    }
}
