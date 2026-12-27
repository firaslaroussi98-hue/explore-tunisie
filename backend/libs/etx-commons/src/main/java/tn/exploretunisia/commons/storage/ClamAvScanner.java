package tn.exploretunisia.commons.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Sends the file to ClamAV over its own protocol (INSTREAM): blocks with their length, then an empty one. */
class ClamAvScanner implements FileScanner {

    private static final Logger log = LoggerFactory.getLogger(ClamAvScanner.class);
    private static final int BLOCK = 64 * 1024;
    private static final int LONGEST_ANSWER = 1024;

    private final String host;
    private final int port;

    ClamAvScanner(String host, int port) {
        this.host = host;
        this.port = port;
    }

    @Override
    public boolean isHarmless(InputStream file) {
        String answer;
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 2_000);
            socket.setSoTimeout(30_000);
            var out = new DataOutputStream(socket.getOutputStream());
            out.write("zINSTREAM\0".getBytes(StandardCharsets.US_ASCII));
            byte[] block = new byte[BLOCK];
            for (int read = file.read(block); read >= 0; read = file.read(block)) {
                out.writeInt(read);
                out.write(block, 0, read);
            }
            out.writeInt(0);
            out.flush();
            answer = new String(socket.getInputStream().readNBytes(LONGEST_ANSWER), StandardCharsets.US_ASCII).replace("\0", "").trim();
        } catch (IOException ex) {
            throw new ScannerUnavailableException("The virus scanner did not answer", ex);
        }
        if (answer.equals("stream: OK")) {
            return true;
        }
        if (answer.startsWith("stream: ") && answer.endsWith(" FOUND")) {
            log.warn("A harmful file was refused: {}", answer.replaceAll("[^A-Za-z0-9 .:_-]", "?"));
            return false;
        }
        // Anything else, such as "size limit exceeded", is no proof that the file is harmless.
        throw new ScannerUnavailableException("The virus scanner could not check a file: " + answer.replaceAll("[^A-Za-z0-9 .:_-]", "?"), null);
    }
}
