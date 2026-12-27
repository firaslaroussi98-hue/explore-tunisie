package tn.exploretunisia.commons.storage;

import java.io.InputStream;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.OptionalLong;

/** A private bucket. Nothing in it has a public address. */
public interface PrivateStorage {

    /** @param headers the browser must send exactly these with its PUT */
    record Upload(URI url, Map<String, String> headers) {
    }

    Upload allowUpload(String key, String contentType, long sizeBytes, Duration validity);

    URI allowDownload(String key, String fileName, Duration validity);

    OptionalLong size(String key);

    byte[] firstBytes(String key, int count);

    /** The whole file. The caller closes it. */
    InputStream open(String key);

    void copy(String from, String to);

    /** Does nothing when the file is already gone. */
    void delete(String key);
}
