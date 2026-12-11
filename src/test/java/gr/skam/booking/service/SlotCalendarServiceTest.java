package gr.skam.booking.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import gr.skam.booking.dto.DaySlots;
import gr.skam.booking.dto.SlotCalendarResponse;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.exception.ResourceNotFoundException;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import static gr.skam.booking.service.ServiceTestSupport.NEXT_MONDAY;
import static gr.skam.booking.service.ServiceTestSupport.NOW;
import static gr.skam.booking.service.ServiceTestSupport.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the free-slot calendar over several days, against H2 with the clock fixed at
 * Monday 2 March 2026, 10:05. The barber is open on Mondays only.
 *
 * <p>Hibernate statistics are on, so a test can count the SQL statements one request runs.
 */
@DataJpaTest
@Import({DefaultAvailabilityService.class, BookingHorizon.class, ShopLookup.class,
        ServiceTestSupport.FixedClockConfig.class})
@TestPropertySource(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
class SlotCalendarServiceTest {

    private static final String SLUG = "kostas-barber";

    private final AvailabilityService service;
    private final TestEntityManager em;
    private final Statistics statistics;

    private ServiceTestSupport.Shop shop;

    SlotCalendarServiceTest(AvailabilityService service, TestEntityManager em,
            EntityManagerFactory entityManagerFactory) {
        this.service = service;
        this.em = em;
        this.statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    @BeforeEach
    void saveShops() {
        shop = ServiceTestSupport.saveShops(em);
    }

    @Test
    void listsEveryDayOfTheRangeIncludingClosedDays() {
        List<DaySlots> days = calendar(TODAY, TODAY.plusDays(6));

        assertThat(days).extracting(DaySlots::date)
                .containsExactlyElementsOf(TODAY.datesUntil(TODAY.plusDays(7)).toList());
        // Today is a Monday, open, but "now" is 10:05.
        assertThat(days.getFirst().startTimes()).first().isEqualTo(LocalTime.of(10, 15));
        assertThat(days.subList(1, 7)).allSatisfy(day -> assertThat(day.startTimes()).isEmpty());
    }

    @Test
    void bookingHidesTimesOnlyOnItsOwnDay() {
        Customer nikos = em.persist(new Customer(shop.barber(), "6912345678"));
        em.persist(new Booking(shop.haircut(), nikos,
                new BookingContact("Nikos P", "nikos@example.com"), NEXT_MONDAY.atTime(10, 0),
                NOW));
        em.flush();

        List<DaySlots> days = calendar(NEXT_MONDAY, NEXT_MONDAY.plusDays(7));

        assertThat(days.getFirst().startTimes()).doesNotContain(LocalTime.of(10, 0))
                .contains(LocalTime.of(10, 30));
        assertThat(days.getLast().startTimes()).contains(LocalTime.of(10, 0));
    }

    @Test
    void singleDayAnswerEqualsTheOneDayRange() {
        List<LocalTime> single = service.availableSlots(SLUG, shop.haircut().getId(),
                NEXT_MONDAY).startTimes();

        assertThat(calendar(NEXT_MONDAY, NEXT_MONDAY.plusDays(1)).getFirst().startTimes())
                .isEqualTo(single)
                .hasSize(34);
    }

    @Test
    void acceptsFourteenDaysAndRejectsFifteen() {
        assertThat(calendar(TODAY, TODAY.plusDays(13))).hasSize(14);
        assertThatThrownBy(() -> calendar(TODAY, TODAY.plusDays(14)))
                .isInstanceOf(InvalidBookingException.class)
                .hasMessageContaining("14 days");
    }

    @Test
    void oneDayRangeIsAllowed() {
        assertThat(calendar(NEXT_MONDAY, NEXT_MONDAY)).hasSize(1);
    }

    @Test
    void rejectsFirstDayAfterLastDay() {
        assertThatThrownBy(() -> calendar(NEXT_MONDAY, TODAY))
                .isInstanceOf(InvalidBookingException.class)
                .hasMessageContaining("must not be after");
    }

    @Test
    void appliesTheSameHorizonAsSingleDays() {
        LocalDate lastDay = TODAY.plusDays(90);

        assertThat(calendar(lastDay.minusDays(13), lastDay)).hasSize(14);
        assertThatThrownBy(() -> calendar(lastDay.minusDays(5), lastDay.plusDays(1)))
                .isInstanceOf(InvalidBookingException.class)
                .hasMessageContaining("90 days");
        assertThatThrownBy(() -> calendar(TODAY.minusDays(1), TODAY))
                .isInstanceOf(InvalidBookingException.class)
                .hasMessageContaining("past");
    }

    @Test
    void rejectsExtremeDatesWithoutDateArithmeticErrors() {
        assertThatThrownBy(() -> calendar(TODAY, LocalDate.MAX))
                .isInstanceOf(InvalidBookingException.class);
        assertThatThrownBy(() -> calendar(LocalDate.MIN, TODAY))
                .isInstanceOf(InvalidBookingException.class);
        assertThatThrownBy(() -> calendar(LocalDate.MAX, LocalDate.MAX))
                .isInstanceOf(InvalidBookingException.class);
    }

    @Test
    void reportsOfferingOfAnotherBusinessAsNotFound() {
        long salonOffering = shop.salonColour().getId();

        assertThatThrownBy(() -> service.availableSlotsBetween(SLUG, salonOffering, TODAY,
                TODAY))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void runsTheSameFourStatementsForAnyNumberOfDays() {
        em.flush();
        em.clear();
        statistics.clear();

        calendar(TODAY, TODAY.plusDays(13));

        // Business, offering, all opening hours, all bookings of the range: one each.
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(4);
    }

    private List<DaySlots> calendar(LocalDate from, LocalDate to) {
        SlotCalendarResponse response = service.availableSlotsBetween(SLUG,
                shop.haircut().getId(), from, to);
        return response.days();
    }
}
