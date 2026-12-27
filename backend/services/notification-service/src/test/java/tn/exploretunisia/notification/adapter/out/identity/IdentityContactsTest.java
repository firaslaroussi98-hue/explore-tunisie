package tn.exploretunisia.notification.adapter.out.identity;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.exploretunisia.notification.application.EmailSendException;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentityContactsTest {

    private HttpServer server;
    private IdentityContacts contacts;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
        String url = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
        contacts = new IdentityContacts(new IdentityHttp(new IdentityProperties(url, url + "/token", "etx-notification", "secret")));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void aPersonWithoutAnAddressIsEmpty() {
        answer("/token", 200, "{\"access_token\":\"t\",\"expires_in\":300}");
        answer("/internal", 404, "{}");
        assertThat(contacts.find(UUID.randomUUID(), false)).isEmpty();
    }

    /** A wrong address of the login server must not look like a person without an address: the email would be given up. */
    @Test
    void aLoginServerThatAnswers404MakesTheEmailWait() {
        answer("/token", 404, "{}");
        assertThatThrownBy(() -> contacts.find(UUID.randomUUID(), false)).isInstanceOf(EmailSendException.class)
                .hasMessageContaining("login server").hasMessageContaining("404");
    }

    private void answer(String path, int status, String json) {
        server.createContext(path, exchange -> {
            exchange.getRequestBody().readAllBytes();
            byte[] body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
    }
}
