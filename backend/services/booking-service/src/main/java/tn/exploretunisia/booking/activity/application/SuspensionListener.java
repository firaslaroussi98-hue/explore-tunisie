package tn.exploretunisia.booking.activity.application;

import java.util.UUID;

/** Is told in the transaction that stores the news. */
public interface SuspensionListener {

    /** @param inDoubt false: it is online again */
    void activityChanged(UUID activity, UUID provider, boolean inDoubt);

    /** @param withNights false: its trips with nights are left out, because they are in doubt without this as well */
    void providerChanged(UUID provider, boolean inDoubt, boolean withNights);

    /** The licence for trips with nights is gone, or back. */
    void licenceChanged(UUID provider, boolean inDoubt);
}
