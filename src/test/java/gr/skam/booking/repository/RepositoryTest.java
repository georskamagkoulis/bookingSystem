package gr.skam.booking.repository;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.BookingStatus;
import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.entity.OpeningHours;
import gr.skam.booking.entity.ServiceOffering;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Persistence tests for the repositories, on an in-memory H2 database.
 *
 * <p>{@code @DataJpaTest} starts only JPA beans and wraps each test in a transaction that
 * is rolled back afterwards, so tests do not see each other's rows.
 */
@DataJpaTest
class RepositoryTest {

    private static final Instant CREATED_AT = Instant.parse("2026-03-01T08:00:00Z");
    private static final LocalDateTime MONDAY_9 = LocalDateTime.parse("2026-03-02T09:00:00");
    private static final LocalDateTime TUESDAY_0 = LocalDateTime.parse("2026-03-03T00:00:00");
    private static final BookingContact CONTACT =
            new BookingContact("Nikos P", "nikos@example.com");

    private final TestEntityManager em;
    private final BusinessRepository businesses;
    private final ServiceOfferingRepository offerings;
    private final CustomerRepository customers;
    private final BookingRepository bookings;
    private final OpeningHoursRepository openingHours;

    private Business barber;
    private Business salon;
    private ServiceOffering haircut;
    private Customer nikos;

    RepositoryTest(TestEntityManager em, BusinessRepository businesses,
            ServiceOfferingRepository offerings, CustomerRepository customers,
            BookingRepository bookings, OpeningHoursRepository openingHours) {
        this.em = em;
        this.businesses = businesses;
        this.offerings = offerings;
        this.customers = customers;
        this.bookings = bookings;
        this.openingHours = openingHours;
    }

    @BeforeEach
    void saveTwoShops() {
        barber = em.persist(new Business("Kostas Barber", "kostas-barber", "2101234567"));
        salon = em.persist(new Business("Maria Salon", "maria-salon", "2107654321"));
        haircut = em.persist(new ServiceOffering(barber, "Haircut", 30, 1200L));
        nikos = em.persist(new Customer(barber, "Nikos P", "6912345678", "nikos@example.com"));
    }

    @Test
    void findsBusinessBySlug() {
        assertThat(businesses.findBySlug("kostas-barber")).contains(barber);
        assertThat(businesses.findBySlug("unknown")).isEmpty();
    }

    @Test
    void rejectsDuplicateSlug() {
        Business copy = new Business("Copy", "kostas-barber", "2100000000");

        // IDENTITY ids make Hibernate run the INSERT inside save(), not at flush.
        assertThatThrownBy(() -> businesses.saveAndFlush(copy))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void listsOnlyActiveOfferingsOfTheBusinessSortedByName() {
        ServiceOffering beard = em.persist(new ServiceOffering(barber, "Beard", 15, 800L));
        ServiceOffering old = em.persist(new ServiceOffering(barber, "Old style", 20, 900L));
        old.deactivate();
        em.persist(new ServiceOffering(salon, "Colour", 90, 4500L));
        em.flush();

        List<ServiceOffering> result = offerings.findActiveByBusinessId(barber.getId());

        assertThat(result).containsExactly(beard, haircut);
    }

    @Test
    void doesNotFindOfferingThroughAnotherBusiness() {
        assertThat(offerings.findByIdAndBusinessId(haircut.getId(), barber.getId()))
                .contains(haircut);
        assertThat(offerings.findByIdAndBusinessId(haircut.getId(), salon.getId()))
                .isEmpty();
    }

    @Test
    void findsReturningCustomerByPhoneOnlyInTheirBusiness() {
        assertThat(customers.findByBusinessIdAndPhone(barber.getId(), "6912345678"))
                .contains(nikos);
        assertThat(customers.findByBusinessIdAndPhone(salon.getId(), "6912345678"))
                .isEmpty();
    }

    @Test
    void rejectsSamePhoneTwiceInOneBusiness() {
        Customer twin = new Customer(barber, "Other", "6912345678", "other@example.com");

        assertThatThrownBy(() -> customers.saveAndFlush(twin))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void bookingEndIsStartPlusOfferingDuration() {
        Booking booking = new Booking(haircut, nikos, CONTACT, MONDAY_9, CREATED_AT);

        assertThat(booking.getEndsAt()).isEqualTo(MONDAY_9.plusMinutes(30));
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(booking.belongsTo(barber)).isTrue();
        assertThat(booking.belongsTo(salon)).isFalse();
    }

    @Test
    void bookingRejectsCustomerOfAnotherBusiness() {
        Customer salonCustomer = em.persist(
                new Customer(salon, "Eleni K", "6998765432", "eleni@example.com"));

        assertThatThrownBy(() -> new Booking(haircut, salonCustomer, CONTACT, MONDAY_9,
                CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void findsConfirmedBookingsInHalfOpenWindow() {
        Booking first = em.persist(new Booking(haircut, nikos, CONTACT, MONDAY_9, CREATED_AT));
        Booking cancelled = em.persist(
                new Booking(haircut, nikos, CONTACT, MONDAY_9.plusHours(1), CREATED_AT));
        cancelled.cancel();
        em.persist(new Booking(haircut, nikos, CONTACT, TUESDAY_0, CREATED_AT));
        em.flush();

        List<Booking> result = bookings.findConfirmedStartingBetween(barber.getId(),
                MONDAY_9.toLocalDate().atStartOfDay(), TUESDAY_0);

        assertThat(result).containsExactly(first);
    }

    @Test
    void lockingLookupFindsBusinessBySlug() {
        assertThat(businesses.findBySlugForUpdate("kostas-barber")).contains(barber);
        assertThat(businesses.findBySlugForUpdate("unknown")).isEmpty();
    }

    @Test
    void findsBookingsThatOverlapASlot() {
        Booking nineToHalfPast = em.persist(
                new Booking(haircut, nikos, CONTACT, MONDAY_9, CREATED_AT));
        em.flush();

        assertThat(bookings.findConfirmedOverlapping(barber.getId(),
                MONDAY_9.plusMinutes(15), MONDAY_9.plusMinutes(45)))
                .containsExactly(nineToHalfPast);
        assertThat(bookings.findConfirmedOverlapping(barber.getId(),
                MONDAY_9.plusMinutes(30), MONDAY_9.plusMinutes(60)))
                .isEmpty();
        assertThat(bookings.findConfirmedOverlapping(barber.getId(),
                MONDAY_9.minusMinutes(30), MONDAY_9))
                .isEmpty();
    }

    @Test
    void listsOpeningPeriodsOfOneWeekdaySortedByTime() {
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
