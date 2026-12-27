package tn.exploretunisia.notification.application;

import tn.exploretunisia.notification.domain.StaffProblem;

import java.time.Instant;
import java.util.OptionalInt;

/** Counts what the team has not been told yet. */
public interface StaffAlertBook {

    void add(StaffProblem problem);

    /** It is over: what was not told yet needs no email any more. */
    void solved(StaffProblem problem);

    /** @param toldBefore the last email about it must be older than this */
    boolean isDue(StaffProblem problem, Instant toldBefore);

    /** @return how many the team is told about now, or nothing when another program was faster */
    OptionalInt take(StaffProblem problem, Instant toldBefore, Instant now);
}
