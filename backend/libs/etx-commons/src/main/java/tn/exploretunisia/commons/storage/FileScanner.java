package tn.exploretunisia.commons.storage;

import java.io.InputStream;

/** Looks for viruses. A file that could not be checked is never accepted. */
public interface FileScanner {

    /**
     * @return false when something harmful was found
     * @throws ScannerUnavailableException no answer: the file has to wait
     */
    boolean isHarmless(InputStream file);
}
