package tn.exploretunisia.commons.work;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.ArrayList;
import java.util.List;

/** Counts what waits in this service. */
public class WaitingWorkCounter {

    private static final Logger log = LoggerFactory.getLogger(WaitingWorkCounter.class);

    private final JdbcClient jdbc;
    private final List<WaitingWork> kinds;
    private final String service;

    public WaitingWorkCounter(JdbcClient jdbc, List<WaitingWork> kinds, String service) {
        this.jdbc = jdbc;
        this.kinds = kinds;
        this.service = service;
    }

    /** One that cannot be counted does not hide the others. */
    public List<WaitingWork.Counted> count() {
        List<WaitingWork.Counted> counts = new ArrayList<>();
        for (WaitingWork kind : kinds) {
            try {
                counts.add(new WaitingWork.Counted(service, kind.name(), jdbc.sql(kind.sql()).query(Integer.class).single()));
            } catch (DataAccessException ex) {
                log.error("Work of the kind {} could not be counted", kind.name(), ex);
            }
        }
        return counts;
    }
}
