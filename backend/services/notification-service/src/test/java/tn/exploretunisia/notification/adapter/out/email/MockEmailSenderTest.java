package tn.exploretunisia.notification.adapter.out.email;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;

class MockEmailSenderTest {

    @Test
    void shouldSuccessfullySendMockEmail() {
        var sender = new MockEmailSender();

        assertThatCode(() ->
            sender.send("user@example.com", "Test Subject", "Test Body")
        ).doesNotThrowAnyException();
    }

    @Test
    void shouldLogEmailContent() {
        var sender = new MockEmailSender();

        // Mock sender logs to console - just verify no exceptions
        assertThatCode(() -> {
            sender.send("user1@example.com", "Subject 1", "Body 1");
            sender.send("user2@example.com", "Subject 2", "Body 2");
        }).doesNotThrowAnyException();
    }
}
