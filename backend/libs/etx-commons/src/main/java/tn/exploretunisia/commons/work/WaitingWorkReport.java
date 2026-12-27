package tn.exploretunisia.commons.work;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionOperations;
import tn.exploretunisia.commons.event.EventEnvelope;
import tn.exploretunisia.commons.outbox.OutboxRecorder;

import java.time.Instant;

/** Every morning, before the team starts. Several programs of one service may do it: the same number counts once. */
public class WaitingWorkReport {

    private final WaitingWorkCounter counter;
    private final OutboxRecorder outbox;
    private final TransactionOperations transaction;

    public WaitingWorkReport(WaitingWorkCounter counter, OutboxRecorder outbox, TransactionOperations transaction) {
        this.counter = counter;
        this.outbox = outbox;
        this.transaction = transaction;
    }

    @Scheduled(cron = "${etx.waiting-work.cron:0 30 6 * * *}", zone = "Africa/Tunis")
    public void report() {
        for (WaitingWork.Counted work : counter.count()) {
            String id = work.service() + ":" + work.work();
            transaction.executeWithoutResult(status -> outbox.record(WaitingWork.TOPIC, "WaitingWork", id,
                    EventEnvelope.of(WaitingWork.COUNTED, 1, id, Instant.now().toEpochMilli(), null, work)));
        }
    }
}
