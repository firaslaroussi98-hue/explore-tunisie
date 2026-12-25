package tn.exploretunisia.payment.shared.error;

import tn.exploretunisia.commons.error.DomainException;

public class ResourceNotFoundException extends DomainException {

    public ResourceNotFoundException(String resource, Object id) {
        super(resource + "_NOT_FOUND", resource + " not found: " + id);
    }
}
