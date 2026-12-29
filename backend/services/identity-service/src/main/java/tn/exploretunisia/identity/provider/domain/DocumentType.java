package tn.exploretunisia.identity.provider.domain;

import java.util.EnumSet;
import java.util.Set;

public enum DocumentType {
    IDENTITY,
    BUSINESS_REGISTRATION,
    /** Only for boat trips, kayaking and other activities at sea. */
    SEA_PERMIT,
    /** Only for trips with nights: selling a stay may need the licence of a travel agency. */
    TRAVEL_LICENCE;

    public static Set<DocumentType> required(boolean offersSeaActivities) {
        return offersSeaActivities ? EnumSet.of(IDENTITY, BUSINESS_REGISTRATION, SEA_PERMIT) : EnumSet.of(IDENTITY, BUSINESS_REGISTRATION);
    }
}
