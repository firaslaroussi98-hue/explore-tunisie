package tn.exploretunisia.commons.storage;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** The type of a file according to its content. The name and the type sent by a browser prove nothing. */
public final class FileSignature {

    /** How many bytes of the file are needed. */
    public static final int LENGTH = 12;
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] RIFF = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP = "WEBP".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private FileSignature() {
    }

    public static boolean matches(String contentType, byte[] start) {
        if ("image/webp".equals(contentType)) {
            // Four bytes of size stand between the two words.
            return startsWith(start, 0, RIFF) && startsWith(start, 8, WEBP);
        }
        byte[] expected = switch (contentType) {
            case "image/png" -> PNG;
            case "image/jpeg" -> JPEG;
            case "application/pdf" -> PDF;
            default -> throw new IllegalArgumentException("Unexpected type " + contentType);
        };
        return startsWith(start, 0, expected);
    }

    private static boolean startsWith(byte[] start, int from, byte[] expected) {
        return start.length >= from + expected.length
                && Arrays.equals(start, from, from + expected.length, expected, 0, expected.length);
    }
}
