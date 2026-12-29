package tn.exploretunisia.identity.partner.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** @param enabled closed unless a setting opens it: the lawyer must first say whether the commission is allowed */
@ConfigurationProperties("etx.partners")
public record PartnerProperties(boolean enabled) {
}
