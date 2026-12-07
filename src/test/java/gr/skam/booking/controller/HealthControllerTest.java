package gr.skam.booking.controller;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Web-layer tests for {@link HealthController}: only the MVC slice is started.
 */
@WebMvcTest(HealthController.class)
class HealthControllerTest {

    /** Fixed moment every test sees as "now", so the response is predictable. */
    private static final Instant FIXED_NOW = Instant.parse("2026-01-15T10:00:00Z");

    private final MockMvcTester mvc;

    // Constructor injection without @Autowired: see src/test/resources/junit-platform.properties.
    HealthControllerTest(MockMvcTester mvc) {
        this.mvc = mvc;
    }

    @Test
    void healthReturnsUpWithTheClockInstant() {
        MvcTestResult result = mvc.get()
                .uri("/api/health")
                .exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson()
                .extractingPath("$.status")
                .isEqualTo("UP");
        assertThat(result).bodyJson()
                .extractingPath("$.checkedAt")
                .isEqualTo(FIXED_NOW.toString()); 
    }

    /**
     * Replaces the application clock in this slice, which does not load {@code TimeConfig}.
     */
    @TestConfiguration
    static class FixedClockConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        }
    }
}
