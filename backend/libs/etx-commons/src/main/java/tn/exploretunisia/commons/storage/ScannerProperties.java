package tn.exploretunisia.commons.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** @param enabled only for a small development machine: production refuses to start without the scanner */
@ConfigurationProperties("etx.scanner")
public record ScannerProperties(@DefaultValue("true") boolean enabled, @DefaultValue("localhost") String host,
                                @DefaultValue("3310") int port) {
}
