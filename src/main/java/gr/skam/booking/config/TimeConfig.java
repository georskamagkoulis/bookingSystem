package gr.skam.booking.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Provides the single {@link Clock} that every time calculation in the application uses.
 *
 * <p>Injecting a clock instead of calling {@code now()} directly lets tests replace it with
 * {@link Clock#fixed} and get repeatable results.
 */
@Configuration
class TimeConfig {

    /** The shop's time zone; all bookings are local to one Greek business. */
    private static final ZoneId SHOP_ZONE = ZoneId.of("Europe/Athens");

    /**
     * Creates the application-wide clock in the shop's time zone.
     *
     * @return a system clock that reports the current instant in Europe/Athens
     */
    @Bean
    Clock clock() {
        return Clock.system(SHOP_ZONE);
    }
}
