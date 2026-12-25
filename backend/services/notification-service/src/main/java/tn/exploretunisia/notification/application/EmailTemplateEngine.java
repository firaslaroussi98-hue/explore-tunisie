package tn.exploretunisia.notification.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tn.exploretunisia.notification.domain.NotificationDomainException;
import tn.exploretunisia.notification.domain.NotificationType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Simple template engine using string substitution.
 */
@Component
public class EmailTemplateEngine {

    private static final Logger log = LoggerFactory.getLogger(EmailTemplateEngine.class);

    private static final Map<NotificationType, String> TEMPLATE_FILES = Map.of(
            NotificationType.BOOKING_CONFIRMED, "templates/booking-confirmed.txt",
            NotificationType.PAYMENT_SUCCEEDED, "templates/payment-succeeded.txt",
            NotificationType.PAYMENT_FAILED, "templates/payment-failed.txt",
            NotificationType.BOOKING_CANCELLED, "templates/booking-cancelled.txt",
            NotificationType.REFUND_COMPLETED, "templates/refund-completed.txt"
    );

    public String render(NotificationType type, Map<String, String> data) {
        String templateFile = TEMPLATE_FILES.get(type);
        if (templateFile == null) {
            throw new NotificationDomainException("No template for notification type: " + type);
        }

        try {
            ClassPathResource resource = new ClassPathResource(templateFile);
            String template = resource.getContentAsString(StandardCharsets.UTF_8);
            return substitute(template, data);
        } catch (IOException e) {
            log.error("Failed to load template {}: {}", templateFile, e.getMessage());
            throw new NotificationDomainException("Failed to load template: " + templateFile, e);
        }
    }

    private String substitute(String template, Map<String, String> data) {
        String result = template;
        for (Map.Entry<String, String> entry : data.entrySet()) {
            result = result.replace("{{" + entry.getKey() + "}}", entry.getValue());
        }
        return result;
    }
}
