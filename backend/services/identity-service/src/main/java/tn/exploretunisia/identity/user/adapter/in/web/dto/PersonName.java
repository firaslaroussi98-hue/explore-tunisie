package tn.exploretunisia.identity.user.adapter.in.web.dto;

/** The same characters as in the login server, which would refuse the others later. */
final class PersonName {

    static final String ALLOWED = "[^<>&\"$%!#?§;*~/\\\\|^=\\[\\]{}()\\p{Cntrl}]*";

    private PersonName() {
    }
}
