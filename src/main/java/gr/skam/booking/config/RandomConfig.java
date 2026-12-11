package gr.skam.booking.config;

import java.security.SecureRandom;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the one {@link SecureRandom} that every secret of the application comes from.
 *
 * <p>One shared instance instead of one per use: seeding a new {@code SecureRandom} can
 * block or cost time, and the platform implementations are safe to call from many
 * threads at once. Being a bean, tests can replace it with a fixed one.
 */
@Configuration
class RandomConfig {

    /**
     * Creates the application-wide source of unpredictable bytes.
     *
     * @return the platform's default strong random generator, seeded by the OS
     */
    @Bean
    SecureRandom secureRandom() {
        return new SecureRandom();
    }
}
