package gr.skam.booking.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;

import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.OpeningHours;
import gr.skam.booking.entity.ServiceOffering;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/**
 * Shared fixed data for the service tests.
 *
 * <p>"Now" is Monday 2 March 2026, 10:05 in Athens (UTC+2, before the switch to summer
 * time). The barber is open on Mondays 09:00-14:00 and 17:00-21:00, closed on Sundays.
 */
final class ServiceTestSupport {

    static final LocalDate TODAY = LocalDate.of(2026, 3, 2);
    static final LocalDate NEXT_MONDAY = TODAY.plusWeeks(1);
    static final LocalDate SUNDAY = TODAY.minusDays(1).plusWeeks(1);
    static final Instant NOW = Instant.parse("2026-03-02T08:05:00Z");

    private ServiceTestSupport() {
    }

    /** Persists two shops; only the barber has opening hours and a haircut offering. */
    static Shop saveShops(TestEntityManager em) {
        Business barber = em.persist(new Business("Kostas Barber", "kostas-barber",
                "2101234567"));
        Business salon = em.persist(new Business("Maria Salon", "maria-salon", "2107654321"));
        ServiceOffering haircut = em.persist(new ServiceOffering(barber, "Haircut", 30, 1200L));
        ServiceOffering colour = em.persist(new ServiceOffering(salon, "Colour", 90, 4500L));
        em.persist(new OpeningHours(barber, DayOfWeek.MONDAY, LocalTime.of(9, 0),
                LocalTime.of(14, 0)));
        em.persist(new OpeningHours(barber, DayOfWeek.MONDAY, LocalTime.of(17, 0),
                LocalTime.of(21, 0)));
        em.flush();
        return new Shop(barber, haircut, salon, colour);
    }

    /** The entities a test may refer to. */
    record Shop(Business barber, ServiceOffering haircut, Business salon,
            ServiceOffering salonColour) {
    }

    /** Provides the cancel token maker, fed by a {@link CountingRandom}. */
    @TestConfiguration
    @Import(CancelTokens.class)
    static class TokenConfig {

        @Bean
        SecureRandom secureRandom() {
            return new CountingRandom();
        }
    }

    /**
     * A predictable stand-in for {@link SecureRandom}: each call fills the bytes with the
     * next value of a counter, so tokens differ between calls but every run is the same.
     */
    static final class CountingRandom extends SecureRandom {

        private static final long serialVersionUID = 1L;

        private byte next;

        @Override
        public void nextBytes(byte[] bytes) {
            next++;
            Arrays.fill(bytes, next);
        }
    }

    /** Replaces the application clock with one fixed at {@link #NOW} in Athens. */
    @TestConfiguration
    static class FixedClockConfig {

        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneId.of("Europe/Athens"));
        }
    }
}
