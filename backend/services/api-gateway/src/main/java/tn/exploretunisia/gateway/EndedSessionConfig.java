package tn.exploretunisia.gateway;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.ReactiveSessionRepository;
import org.springframework.session.Session;
import reactor.core.publisher.Mono;

/**
 * A page makes several calls at once. When one of them ends the session, the others still try to save it and used to
 * fail with a 500. There is nothing left to save then: their answer goes out, and the next call says 401.
 */
@Configuration
class EndedSessionConfig {

    @Bean
    static BeanPostProcessor endedSessions() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String name) {
                return bean instanceof ReactiveSessionRepository<?> sessions ? new Tolerant<>(sessions) : bean;
            }
        };
    }

    record Tolerant<S extends Session>(ReactiveSessionRepository<S> sessions) implements ReactiveSessionRepository<S> {

        @Override
        public Mono<S> createSession() {
            return sessions.createSession();
        }

        /** Spring Session has no type of its own for this. Everything else stays an error. */
        @Override
        public Mono<Void> save(S session) {
            return sessions.save(session).onErrorResume(IllegalStateException.class,
                    ex -> "Session was invalidated".equals(ex.getMessage()) ? Mono.empty() : Mono.error(ex));
        }

        @Override
        public Mono<S> findById(String id) {
            return sessions.findById(id);
        }

        @Override
        public Mono<Void> deleteById(String id) {
            return sessions.deleteById(id);
        }
    }
}
