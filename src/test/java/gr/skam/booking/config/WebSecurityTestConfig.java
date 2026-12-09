package gr.skam.booking.config;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * Loads the real security rules into {@code @WebMvcTest} slices, which do not pick up
 * {@code @Configuration} classes by themselves, plus a fixed clock for token dates.
 *
 * <p>Without it the slice would fall back to Spring Boot's default security, which locks
 * every endpoint, and the tests would check rules the application does not use. The
 * owner repository is not provided here: each test mocks it with {@code @MockitoBean}.
 */
@TestConfiguration
@Import({SecurityConfig.class, JwtConfig.class})
public class WebSecurityTestConfig {

    /** The moment every web test sees as "now": Monday 2 March 2026, 10:05 in Athens. */
    public static final Instant NOW = Instant.parse("2026-03-02T08:05:00Z");

    @Bean
    Clock clock() {
        return Clock.fixed(NOW, ZoneId.of("Europe/Athens"));
    }
}
