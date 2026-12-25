package tn.exploretunisia.booking;

import tn.exploretunisia.booking.shared.config.SecurityConfig;
import tn.exploretunisia.testsupport.EndpointRulesContract;

class EndpointRulesTest extends EndpointRulesContract {

    EndpointRulesTest() {
        super(SecurityConfig.class, "tn.exploretunisia.booking");
    }
}
