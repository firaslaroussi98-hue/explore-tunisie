package tn.exploretunisia.assistant;

import tn.exploretunisia.assistant.shared.config.SecurityConfig;
import tn.exploretunisia.testsupport.EndpointRulesContract;

class EndpointRulesTest extends EndpointRulesContract {

    EndpointRulesTest() {
        super(SecurityConfig.class, "tn.exploretunisia.assistant");
    }
}
