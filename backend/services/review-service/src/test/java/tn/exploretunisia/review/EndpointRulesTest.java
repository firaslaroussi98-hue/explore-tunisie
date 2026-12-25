package tn.exploretunisia.review;

import tn.exploretunisia.review.shared.config.SecurityConfig;
import tn.exploretunisia.testsupport.EndpointRulesContract;

class EndpointRulesTest extends EndpointRulesContract {

    EndpointRulesTest() {
        super(SecurityConfig.class, "tn.exploretunisia.review");
    }
}
