package tn.exploretunisia.identity.provider.application;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** The type of a file according to its content. The name and the type sent by a browser prove nothing. */
final class FileSignature {

    static final int LENGTH = 8;
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private FileSignature() {
    }

    static boolean matches(String contentType, byte[] start) {
        byte[] expected = switch (contentType) {
            case "image/png" -> PNG;
            case "image/jpeg" -> JPEG;
            case "application/pdf" -> PDF;
            default -> throw new IllegalArgumentException("Unexpected type " + contentType);
        };
        return start.length >= expected.length && Arrays.equals(expected, Arrays.copyOf(start, expected.length));
    }
}
