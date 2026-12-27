package tn.exploretunisia.commons.storage;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Every answer that is not a clear "OK" keeps the file out. The real ClamAV is in the tests of the services. */
class ClamAvScannerTest {

    private final byte[] file = new byte[150_000];

    @Test
    void theWholeFileIsSentAndOnlyAClearAnswerCounts() throws Exception {
        assertThat(answered("stream: OK\0")).isTrue();
        assertThat(answered("stream: Win.Test.EICAR_HDB-1 FOUND\0")).isFalse();
        for (String unclear : new String[]{"", "INSTREAM size limit exceeded. ERROR\0", "stream: OK FOUND?", "OK"}) {
            assertThatThrownBy(() -> answered(unclear)).as(unclear).isInstanceOf(ScannerUnavailableException.class);
        }
    }

    @Test
    void aScannerThatIsDownKeepsTheFileOut() throws Exception {
        int port;
        try (ServerSocket server = new ServerSocket(0)) {
            port = server.getLocalPort();
        }
        assertThatThrownBy(() -> new ClamAvScanner("localhost", port).isHarmless(new ByteArrayInputStream(file)))
                .isInstanceOf(ScannerUnavailableException.class);
    }

    private boolean answered(String answer) throws Exception {
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            CompletableFuture<Integer> received = CompletableFuture.supplyAsync(() -> receive(server, answer));
            boolean harmless = new ClamAvScanner(server.getInetAddress().getHostAddress(), server.getLocalPort())
                    .isHarmless(new ByteArrayInputStream(file));
            assertThat(received.get()).isEqualTo(file.length);
            return harmless;
        }
    }

    private static int receive(ServerSocket server, String answer) {
        try (var socket = server.accept()) {
            var in = new DataInputStream(socket.getInputStream());
            assertThat(new String(in.readNBytes(10), StandardCharsets.US_ASCII)).isEqualTo("zINSTREAM\0");
            var all = new ByteArrayOutputStream();
            for (int length = in.readInt(); length > 0; length = in.readInt()) {
                all.write(in.readNBytes(length));
            }
            socket.getOutputStream().write(answer.getBytes(StandardCharsets.US_ASCII));
            return all.size();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
