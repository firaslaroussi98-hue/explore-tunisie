package tn.exploretunisia.identity.provider.domain;

import java.util.EnumSet;
import java.util.Set;

public enum DocumentType {
    IDENTITY,
    BUSINESS_REGISTRATION,
    /** Only for boat trips, kayaking and other activities at sea. */
    SEA_PERMIT;

    public static Set<DocumentType> required(boolean offersSeaActivities) {
        return offersSeaActivities ? EnumSet.allOf(DocumentType.class) : EnumSet.of(IDENTITY, BUSINESS_REGISTRATION);
    }
}
