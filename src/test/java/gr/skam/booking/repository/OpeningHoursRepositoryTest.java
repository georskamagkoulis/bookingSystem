package gr.skam.booking.repository;

import java.time.DayOfWeek;
import java.time.LocalTime;

import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.OpeningHours;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import static org.assertj.core.api.Assertions.assertThat;

/** Persistence tests for the weekly opening hours of a business, on in-memory H2. */
@DataJpaTest
class OpeningHoursRepositoryTest {

    private final TestEntityManager em;
    private final OpeningHoursRepository openingHours;

    OpeningHoursRepositoryTest(TestEntityManager em, OpeningHoursRepository openingHours) {
        this.em = em;
        this.openingHours = openingHours;
    }

    @Test
    void listsOpeningPeriodsOfOneWeekdaySortedByTime() {
        Business barber = em.persist(new Business("Kostas Barber", "kostas-barber",
                "2101234567"));
        OpeningHours evening = em.persist(new OpeningHours(barber, DayOfWeek.MONDAY,
                LocalTime.of(17, 0), LocalTime.of(21, 0)));
        OpeningHours morning = em.persist(new OpeningHours(barber, DayOfWeek.MONDAY,
                LocalTime.of(9, 0), LocalTime.of(14, 0)));
        em.persist(new OpeningHours(barber, DayOfWeek.TUESDAY,
                LocalTime.of(9, 0), LocalTime.of(14, 0)));
        em.flush();

        assertThat(openingHours.findByBusinessIdAndDayOfWeekOrderByOpensAt(barber.getId(),
                DayOfWeek.MONDAY))
                .containsExactly(morning, evening);
        assertThat(openingHours.findByBusinessIdAndDayOfWeekOrderByOpensAt(barber.getId(),
                DayOfWeek.SUNDAY))
                .isEmpty();
    }
}
