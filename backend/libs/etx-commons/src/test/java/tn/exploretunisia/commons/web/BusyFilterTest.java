package tn.exploretunisia.commons.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class BusyFilterTest {

    private final BusyFilter filter = new BusyFilter(1);

    @Test
    void refusesAtOnceWhatItCannotHoldAndWorksAgainAfterwards() throws Exception {
        MockHttpServletResponse refused = new MockHttpServletResponse();
        MockHttpServletResponse health = new MockHttpServletResponse();
        filter.doFilter(request("/api/v1/activities"), new MockHttpServletResponse(), (ignored, unused) -> {
            filter.doFilter(request("/api/v1/activities"), refused, (a, b) -> {
                throw new AssertionError("one too many");
            });
            filter.doFilter(request("/actuator/health"), health, (a, b) -> health.setStatus(299));
        });
        assertThat(refused.getStatus()).isEqualTo(503);
        assertThat(refused.getHeader("Retry-After")).isEqualTo("5");
        assertThat(refused.getContentType()).startsWith("application/problem+json");
        assertThat(refused.getContentAsString()).contains("\"code\":\"BUSY\"");
        assertThat(health.getStatus()).isEqualTo(299);

        MockHttpServletResponse next = new MockHttpServletResponse();
        filter.doFilter(request("/api/v1/activities"), next, (a, b) -> next.setStatus(299));
        assertThat(next.getStatus()).isEqualTo(299);
    }

    private static MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        return request;
    }
}
