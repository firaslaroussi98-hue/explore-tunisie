package tn.exploretunisia.identity.provider.adapter.out.keycloak;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("etx.keycloak")
public record KeycloakProperties(String url, String realm, String clientId, String clientSecret) {

    @Override
    public String toString() {
        return "KeycloakProperties[url=" + url + ", realm=" + realm + ", clientId=" + clientId + "]";
    }
}
