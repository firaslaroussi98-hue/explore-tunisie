package tn.exploretunisia.commons.storage;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class FileSignatureTest {

    @Test
    void theContentDecidesNotTheAnnouncedType() {
        byte[] pdf = "%PDF-1.7".getBytes(StandardCharsets.US_ASCII);
        assertThat(FileSignature.matches("application/pdf", pdf)).isTrue();
        assertThat(FileSignature.matches("image/png", pdf)).isFalse();
        assertThat(FileSignature.matches("application/pdf", "<html>".getBytes(StandardCharsets.US_ASCII))).isFalse();
        assertThat(FileSignature.matches("image/jpeg", new byte[]{(byte) 0xFF})).as("too short").isFalse();
        assertThat(FileSignature.matches("image/webp", "RIFF\1\2\3\4WEBP".getBytes(StandardCharsets.US_ASCII))).isTrue();
        assertThat(FileSignature.matches("image/webp", "RIFF\1\2\3\4WAVE".getBytes(StandardCharsets.US_ASCII))).isFalse();
    }
}
