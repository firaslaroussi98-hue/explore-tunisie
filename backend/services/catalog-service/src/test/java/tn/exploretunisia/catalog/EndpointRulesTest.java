package tn.exploretunisia.catalog;

import tn.exploretunisia.catalog.shared.config.SecurityConfig;
import tn.exploretunisia.testsupport.EndpointRulesContract;

class EndpointRulesTest extends EndpointRulesContract {

    EndpointRulesTest() {
        super(SecurityConfig.class, "tn.exploretunisia.catalog");
    }
}
