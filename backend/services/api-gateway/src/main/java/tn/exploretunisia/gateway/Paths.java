package tn.exploretunisia.gateway;

import org.springframework.http.server.PathContainer.PathSegment;
import org.springframework.http.server.reactive.ServerHttpRequest;

import java.util.stream.Collectors;

final class Paths {

    private Paths() {
    }

    /** As the routes and the access rules read it: {@code /%6Cogin} is {@code /login}. The raw text would open a way around the limits. */
    static String of(ServerHttpRequest request) {
        return request.getPath().elements().stream()
                .map(element -> element instanceof PathSegment segment ? segment.valueToMatch() : element.value())
                .collect(Collectors.joining());
    }
}
