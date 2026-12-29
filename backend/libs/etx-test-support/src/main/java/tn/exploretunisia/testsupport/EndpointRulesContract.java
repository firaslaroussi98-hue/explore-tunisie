package tn.exploretunisia.testsupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import tn.exploretunisia.commons.security.ServiceSecurityAutoConfiguration;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fails when a controller method has no explicit access rule. A caller holding every role is
 * only refused by the final "deny all", which means nobody decided who may use the endpoint.
 */
public abstract class EndpointRulesContract {

    private static final Authentication EVERY_ROLE = new TestingAuthenticationToken("user", "n/a",
            "ROLE_TRAVELER", "ROLE_PROVIDER", "ROLE_PARTNER", "ROLE_ADMIN", "ROLE_MODERATOR", "ROLE_SUPPORT", "ROLE_FINANCE",
            "ROLE_SERVICE", "ROLE_CONTACT_READER", "ROLE_SUPER_ADMIN", "ROLE_ACCOUNT_CHECKER");

    private final Class<?> securityConfig;
    private final String basePackage;
    private AnnotationConfigWebApplicationContext context;

    protected EndpointRulesContract(Class<?> securityConfig, String basePackage) {
        this.securityConfig = securityConfig;
        this.basePackage = basePackage;
    }

    @EnableWebMvc
    static class Mvc {
        @org.springframework.context.annotation.Bean
        org.springframework.security.oauth2.jwt.JwtDecoder jwtDecoder() {
            return token -> {
                throw new UnsupportedOperationException();
            };
        }
    }

    @BeforeEach
    void start() {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.register(Mvc.class, securityConfig, ServiceSecurityAutoConfiguration.class);
        context.refresh();
    }

    @AfterEach
    void stop() {
        context.close();
    }

    @Test
    void everyEndpointHasAnExplicitRule() throws Exception {
        List<Endpoint> endpoints = endpoints();
        assertThat(endpoints).as("endpoints found in " + basePackage).isNotEmpty();
        assertThat(endpoints).filteredOn(endpoint -> !allowed(endpoint)).as("endpoints without a rule").isEmpty();
    }

    @Test
    void anUnknownPathIsDeniedEvenWithEveryRole() {
        assertThat(allowed(new Endpoint("GET", "/api/v1/not-declared"))).isFalse();
    }

    @Test
    void onlyAdministratorsReadTheAuditLogAndTheFailedEvents() {
        for (Endpoint endpoint : List.of(new Endpoint("GET", "/api/v1/admin/audit-log/some-service"),
                new Endpoint("GET", "/api/v1/admin/failed-events/some-service"),
                new Endpoint("POST", "/api/v1/admin/failed-events/some-service/x/retry"),
                new Endpoint("POST", "/api/v1/admin/failed-events/some-service/x/give-up"))) {
            assertThat(allowed("ADMIN", endpoint.method(), endpoint.path())).as(endpoint.path()).isTrue();
            assertThat(List.of("MODERATOR", "SUPPORT", "FINANCE", "PROVIDER", "PARTNER", "TRAVELER", "SERVICE", "CONTACT_READER"))
                    .as(endpoint.path()).noneMatch(role -> allowed(role, endpoint.method(), endpoint.path()));
        }
    }

    /** A super administrator has the role ADMIN too, but an administrator is not a super administrator. */
    @Test
    void onlyTheSuperAdministratorOpensTheArchiveAndTheHistory() {
        for (Endpoint endpoint : List.of(new Endpoint("GET", "/api/v1/admin/history/some-service"),
                new Endpoint("GET", "/api/v1/admin/archive/things"),
                new Endpoint("POST", "/api/v1/admin/archive/things/x/restore"))) {
            assertThat(allowed("SUPER_ADMIN", endpoint.method(), endpoint.path())).as(endpoint.path()).isTrue();
            assertThat(List.of("ADMIN", "MODERATOR", "SUPPORT", "FINANCE", "PROVIDER", "PARTNER", "TRAVELER", "SERVICE", "CONTACT_READER",
                    "ACCOUNT_CHECKER")).as(endpoint.path()).noneMatch(role -> allowed(role, endpoint.method(), endpoint.path()));
        }
    }

    /** For the tests of a service: may somebody with only this role call the endpoint? */
    protected boolean allowed(String role, String method, String path) {
        return allowed(new Endpoint(method, path), new TestingAuthenticationToken("user", "n/a", "ROLE_" + role));
    }

    private boolean allowed(Endpoint endpoint) {
        return allowed(endpoint, EVERY_ROLE);
    }

    private boolean allowed(Endpoint endpoint, Authentication caller) {
        SecurityFilterChain chain = context.getBean(SecurityFilterChain.class);
        AuthorizationFilter filter = chain.getFilters().stream()
                .filter(AuthorizationFilter.class::isInstance).map(AuthorizationFilter.class::cast)
                .findFirst().orElseThrow();
        MockHttpServletRequest request = new MockHttpServletRequest(context.getServletContext(), endpoint.method(),
                endpoint.path());
        request.setServletPath(endpoint.path());
        var result = filter.getAuthorizationManager().authorize(() -> caller, request);
        return result != null && result.isGranted();
    }

    private List<Endpoint> endpoints() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Endpoint> endpoints = new ArrayList<>();
        for (var bean : scanner.findCandidateComponents(basePackage)) {
            Class<?> controller = ClassUtils.forName(bean.getBeanClassName(), getClass().getClassLoader());
            RequestMapping type = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
            String[] prefixes = type == null || type.path().length == 0 ? new String[]{""} : type.path();
            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null) {
                    continue;
                }
                String[] paths = mapping.path().length == 0 ? new String[]{""} : mapping.path();
                for (String prefix : prefixes) {
                    for (String path : paths) {
                        for (RequestMethod http : mapping.method()) {
                            endpoints.add(new Endpoint(http.name(), (prefix + path).replaceAll("\\{[^/]+}", "x")));
                        }
                    }
                }
            }
        }
        return endpoints;
    }

    private record Endpoint(String method, String path) {
    }
}
