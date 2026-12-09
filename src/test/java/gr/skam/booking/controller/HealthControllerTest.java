package gr.skam.booking.controller;

import java.time.Instant;

import gr.skam.booking.config.WebSecurityTestConfig;
import gr.skam.booking.repository.OwnerAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Web-layer tests for {@link HealthController}: only the MVC slice is started.
 */
@WebMvcTest(HealthController.class)
@MockitoBean(types = OwnerAccountRepository.class)
@Import(WebSecurityTestConfig.class)
class HealthControllerTest {

    /** Fixed moment every test sees as "now", so the response is predictable. */
    private static final Instant FIXED_NOW = WebSecurityTestConfig.NOW;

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

}
