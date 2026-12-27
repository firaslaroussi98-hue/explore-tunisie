package tn.exploretunisia.booking.activity.application;

import java.util.UUID;

/** Is told in the transaction that stores the news. */
public interface SuspensionListener {

    /** @param inDoubt false: it is online again */
    void activityChanged(UUID activity, UUID provider, boolean inDoubt);

    void providerChanged(UUID provider, boolean inDoubt);
}
