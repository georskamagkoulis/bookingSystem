package gr.skam.booking.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import gr.skam.booking.dto.ServiceOfferingResponse;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import static gr.skam.booking.service.ServiceTestSupport.NEXT_MONDAY;
import static gr.skam.booking.service.ServiceTestSupport.NOW;
import static gr.skam.booking.service.ServiceTestSupport.SUNDAY;
import static gr.skam.booking.service.ServiceTestSupport.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tests the read-only services that feed the booking page. */
@DataJpaTest
@Import({DefaultBookingService.class, DefaultCatalogService.class, ShopLookup.class,
        ServiceTestSupport.FixedClockConfig.class})
class AvailabilityAndCatalogServiceTest {

    private static final String SLUG = "kostas-barber";

    private final BookingService availability;
    private final CatalogService catalog;
    private final TestEntityManager em;

    private ServiceTestSupport.Shop shop;

    AvailabilityAndCatalogServiceTest(BookingService availability,
            CatalogService catalog, TestEntityManager em) {
        this.availability = availability;
        this.catalog = catalog;
        this.em = em;
    }

    @BeforeEach
    void saveShops() {
        shop = ServiceTestSupport.saveShops(em);
    }

    @Test
    void offersEveryQuarterHourThatFitsInsideTheOpeningPeriods() {
        List<LocalTime> times = slotsOn(NEXT_MONDAY);

        // 09:00-13:30 is 19 starts, 17:00-20:30 is 15 starts.
        assertThat(times).hasSize(34);
        assertThat(times).startsWith(LocalTime.of(9, 0), LocalTime.of(9, 15));
        assertThat(times).contains(LocalTime.of(13, 30), LocalTime.of(17, 0));
        assertThat(times).doesNotContain(LocalTime.of(13, 45), LocalTime.of(16, 45));
        assertThat(times).endsWith(LocalTime.of(20, 30));
    }

    @Test
    void hidesStartsThatWouldOverlapABooking() {
        Customer nikos = em.persist(new Customer(shop.barber(), "Nikos P", "6912345678",
                "nikos@example.com"));
        em.persist(new Booking(shop.haircut(), nikos,
                new BookingContact("Nikos P", "nikos@example.com"), NEXT_MONDAY.atTime(10, 0),
                NOW));
        em.flush();

        List<LocalTime> times = slotsOn(NEXT_MONDAY);

        assertThat(times).doesNotContain(LocalTime.of(9, 45), LocalTime.of(10, 0),
                LocalTime.of(10, 15));
        assertThat(times).contains(LocalTime.of(9, 30), LocalTime.of(10, 30));
    }

    @Test
    void hidesStartsThatAreAlreadyInThePast() {
        // "Now" is 10:05 today.
        assertThat(slotsOn(TODAY)).first().isEqualTo(LocalTime.of(10, 15));
    }

    @Test
    void answersTheLastDayOfTheHorizonAndRejectsTheDayAfter() {
        LocalDate lastDay = TODAY.plusDays(90);
        long haircut = shop.haircut().getId();

        // The last day is a Sunday, when the shop is closed: an empty answer, no error.
        assertThat(slotsOn(lastDay)).isEmpty();
        assertThat(slotsOn(lastDay.minusDays(6))).isNotEmpty();
        assertThatThrownBy(() -> availability.availableSlots(SLUG, haircut, lastDay.plusDays(1)))
                .isInstanceOf(InvalidBookingException.class)
                .hasMessageContaining("90 days");
    }

    @Test
    void rejectsPastAndExtremeDatesWithoutDateArithmeticErrors() {
        long haircut = shop.haircut().getId();

        assertThatThrownBy(() -> availability.availableSlots(SLUG, haircut, TODAY.minusDays(1)))
                .isInstanceOf(InvalidBookingException.class);
        assertThatThrownBy(() -> availability.availableSlots(SLUG, haircut, LocalDate.MAX))
                .isInstanceOf(InvalidBookingException.class);
        assertThatThrownBy(() -> availability.availableSlots(SLUG, haircut, LocalDate.MIN))
                .isInstanceOf(InvalidBookingException.class);
        assertThatThrownBy(() -> availability.availableSlots(SLUG, haircut,
                LocalDate.of(9999, 12, 31)))
                .isInstanceOf(InvalidBookingException.class);
    }

    @Test
    void offersNothingOnAClosedDay() {
        assertThat(slotsOn(SUNDAY)).isEmpty();
    }

    @Test
    void reportsOfferingOfAnotherBusinessAsNotFound() {
        long salonOffering = shop.salonColour().getId();

        assertThatThrownBy(() -> availability.availableSlots(SLUG, salonOffering, NEXT_MONDAY))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void returnsPublicBusinessDetails() {
        assertThat(catalog.business(SLUG).name()).isEqualTo("Kostas Barber");
    }

    @Test
    void listsOnlyActiveOfferings() {
        shop.haircut().deactivate();

        List<ServiceOfferingResponse> offerings = catalog.offerings(SLUG);

        assertThat(offerings).isEmpty();
    }

    @Test
    void reportsUnknownBusinessAsNotFound() {
        assertThatThrownBy(() -> catalog.offerings("unknown"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private List<LocalTime> slotsOn(LocalDate date) {
        return availability.availableSlots(SLUG, shop.haircut().getId(), date).startTimes();
    }
}
