package tn.exploretunisia.identity.provider.adapter.out.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;

/** @param publicEndpoint the address browsers use; signed links are only valid for it */
@ConfigurationProperties("etx.storage")
public record StorageProperties(URI endpoint, URI publicEndpoint, String accessKey, String secretKey, String bucket) {

    @Override
    public String toString() {
        return "StorageProperties[endpoint=" + endpoint + ", bucket=" + bucket + "]";
    }
}
