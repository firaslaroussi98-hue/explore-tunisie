package tn.exploretunisia.notification.application;

import tn.exploretunisia.notification.domain.StaffWork;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/** What waits in the services, and which part of the team was told today. */
public interface WaitingWorkBook {

    /** Does nothing when a later count is already here. */
    void save(String service, StaffWork work, int waiting, Instant countedAt);

    /** All services together. A count from before says nothing about today. */
    Map<StaffWork, Integer> countedSince(Instant start);

    boolean isTold(String role, LocalDate day);

    /** @return false when another program was faster */
    boolean markTold(String role, LocalDate day);
}
