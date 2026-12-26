package tn.exploretunisia.booking;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tn.exploretunisia.testsupport.TestInfrastructure;

/** The whole service with real PostgreSQL and Kafka. One application for all tests. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(BookingSamples.class)
@ActiveProfiles("test")
@Tag("integration")
public abstract class BookingIntegrationTest {

    @DynamicPropertySource
    static void infrastructure(DynamicPropertyRegistry registry) {
        TestInfrastructure.postgres(registry);
        TestInfrastructure.kafka(registry);
    }
}
