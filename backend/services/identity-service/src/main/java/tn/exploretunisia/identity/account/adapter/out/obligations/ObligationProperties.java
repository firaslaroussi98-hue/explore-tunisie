package tn.exploretunisia.identity.account.adapter.out.obligations;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("etx.obligations")
record ObligationProperties(String bookingUrl, String paymentUrl, String tokenUrl, String clientId, String clientSecret) {

    @Override
    public String toString() {
        return "ObligationProperties[bookingUrl=" + bookingUrl + ", paymentUrl=" + paymentUrl + ", clientId=" + clientId + "]";
    }
}
