package tn.exploretunisia.notification.adapter.out.identity;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("etx.identity")
record IdentityProperties(String url, String tokenUrl, String clientId, String clientSecret) {

    @Override
    public String toString() {
        return "IdentityProperties[url=" + url + ", clientId=" + clientId + "]";
    }
}
