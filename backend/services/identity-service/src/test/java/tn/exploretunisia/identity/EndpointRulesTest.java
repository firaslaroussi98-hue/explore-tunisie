package tn.exploretunisia.identity;

import tn.exploretunisia.identity.shared.config.SecurityConfig;
import tn.exploretunisia.testsupport.EndpointRulesContract;

class EndpointRulesTest extends EndpointRulesContract {

    EndpointRulesTest() {
        super(SecurityConfig.class, "tn.exploretunisia.identity");
    }
}
