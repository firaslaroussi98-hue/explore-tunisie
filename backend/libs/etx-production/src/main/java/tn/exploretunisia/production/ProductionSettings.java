package tn.exploretunisia.production;

import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Reads every setting of a program, also the ones added later, and names those that are not safe in production. The
 * values are never shown: a wrong secret is still a secret.
 */
public final class ProductionSettings {

    /** "dev-only-", also in hexadecimal; the passwords of the development databases; the secret of the simulator. */
    private static final Pattern DEVELOPMENT = Pattern.compile("dev-only-.*|6465762d6f6e6c79.*|[a-z_]+_pw|local-simulator-only|admin|postgres");
    private static final Pattern SECRET = Pattern.compile(".*(password|secret|secret-key|salt|(images|accounts)\\.key)$");
    private static final Pattern THIS_COMPUTER = Pattern.compile(".*(localhost|127\\.0\\.0\\.1|\\[::1]).*");
    /** Ours start with these; others describe the machine or the framework. */
    private static final List<String> READ = List.of("etx.", "spring.", "server.", "springdoc.");
    /** Addresses that browsers and emails use. */
    private static final Set<String> PUBLIC = Set.of("etx.site.url", "etx.payment.site-url", "etx.storage.public-endpoint",
            "etx.storage-public-url", "etx.keycloak.public-url", "etx.keycloak.logout-uri", "etx.keycloak.issuer",
            "spring.security.oauth2.resourceserver.jwt.issuer-uri");
    private static final Map<String, Predicate<String>> MUST_BE = Map.of(
            "server.reactive.session.cookie.secure", "true"::equals,
            "etx.scanner.enabled", "true"::equals,
            "etx.site.contact-email", Pattern.compile("[^@\\s]+@[^@\\s]+\\.(?!test$|example$|invalid$)[a-z]{2,}").asMatchPredicate(),
            "springdoc.api-docs.enabled", "false"::equals);

    private ProductionSettings() {
    }

    /** @return what is wrong, by the name of the setting */
    public static Map<String, String> problems(ConfigurableEnvironment environment) {
        Map<String, String> problems = new TreeMap<>();
        environment.getPropertySources().stream().filter(EnumerablePropertySource.class::isInstance)
                .flatMap(source -> List.of(((EnumerablePropertySource<?>) source).getPropertyNames()).stream()).distinct()
                // The simulator refuses production by itself.
                .filter(name -> READ.stream().anyMatch(name::startsWith) && !name.contains(".sandbox."))
                .forEach(name -> {
                    String problem = problem(environment, name, environment.getProperty(name, ""));
                    if (problem != null) {
                        problems.put(name, problem);
                    }
                });
        return problems;
    }

    private static String problem(ConfigurableEnvironment environment, String name, String value) {
        if (SECRET.matcher(name).matches()) {
            boolean unused = name.startsWith("spring.mail.") && !environment.getProperty("etx.email.enabled", Boolean.class, true);
            if (value.isBlank()) {
                return unused ? null : "is empty";
            }
            return DEVELOPMENT.matcher(value).matches() ? "still has the value from development, which is public" : null;
        }
        if (MUST_BE.containsKey(name)) {
            return MUST_BE.get(name).test(value) ? null : "must not be '" + value + "'";
        }
        if (THIS_COMPUTER.matcher(value).matches()) {
            return "still points to this computer";
        }
        return PUBLIC.contains(name) && !"https".equals(scheme(value)) ? "must start with https" : null;
    }

    private static String scheme(String address) {
        try {
            return URI.create(address).getScheme();
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
