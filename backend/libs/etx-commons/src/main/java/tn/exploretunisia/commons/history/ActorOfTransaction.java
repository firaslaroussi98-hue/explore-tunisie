package tn.exploretunisia.commons.history;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.TransactionExecution;
import org.springframework.transaction.TransactionExecutionListener;

/** Tells the database who is signed in, for the history. PostgreSQL forgets it at the end of the transaction. */
class ActorOfTransaction implements TransactionExecutionListener {

    private final JdbcClient jdbc;

    ActorOfTransaction(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void afterBegin(TransactionExecution transaction, Throwable failure) {
        if (failure == null && !transaction.isReadOnly()
                && SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken caller) {
            jdbc.sql("SELECT set_config('etx.actor', ?, true)").param(caller.getToken().getSubject()).query(String.class).single();
        }
    }
}
