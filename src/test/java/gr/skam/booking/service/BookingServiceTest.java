package gr.skam.booking.service;

import java.time.LocalDateTime;
import java.time.LocalTime;

import gr.skam.booking.dto.BookingRequest;
import gr.skam.booking.dto.BookingResponse;
import gr.skam.booking.entity.BookingStatus;
import gr.skam.booking.exception.BookingConflictException;
import gr.skam.booking.exception.InvalidBookingException;
import gr.skam.booking.exception.ResourceNotFoundException;
import gr.skam.booking.repository.BookingRepository;
import gr.skam.booking.repository.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import static gr.skam.booking.service.ServiceTestSupport.NEXT_MONDAY;
import static gr.skam.booking.service.ServiceTestSupport.SUNDAY;
import static gr.skam.booking.service.ServiceTestSupport.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the booking rules against a real (H2) database, so the overlap query and the
 * lock run for real instead of being mocked.
 */
@DataJpaTest
@Import({DefaultBookingService.class, ShopLookup.class,
        ServiceTestSupport.FixedClockConfig.class})
class BookingServiceTest {

    private static final String SLUG = "kostas-barber";
    private static final String PHONE = "6912345678";

    private final BookingService service;
    private final TestEntityManager em;
    private final BookingRepository bookings;
    private final CustomerRepository customers;

    private ServiceTestSupport.Shop shop;

    BookingServiceTest(BookingService service, TestEntityManager em,
            BookingRepository bookings, CustomerRepository customers) {
        this.service = service;
        this.em = em;
        this.bookings = bookings;
        this.customers = customers;
    }

    @BeforeEach
    void saveShops() {
        shop = ServiceTestSupport.saveShops(em);
    }

    @Test
    void booksFreeSlotAndSavesNewCustomer() {
        BookingResponse response = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));

        assertThat(response.startsAt()).isEqualTo(NEXT_MONDAY.atTime(10, 0));
        assertThat(response.endsAt()).isEqualTo(NEXT_MONDAY.atTime(10, 30));
        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(customers.findByBusinessIdAndPhone(shop.barber().getId(), PHONE))
                .isPresent();
    }

    @Test
    void reusesReturningCustomerByPhone() {
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(11, 0)));

        assertThat(customers.count()).isEqualTo(1);
    }

    @Test
    void allowsBookingThatStartsWhenThePreviousEnds() {
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));

        BookingResponse next = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 30)));

        assertThat(next.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void rejectsBookingThatStartsInsideAnExistingOne() {
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));

        assertThatThrownBy(() -> service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 15))))
                .isInstanceOf(BookingConflictException.class);
    }

    @Test
    void rejectsBookingThatEndsInsideAnExistingOne() {
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));

        assertThatThrownBy(() -> service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(9, 45))))
                .isInstanceOf(BookingConflictException.class);
    }

    @Test
    void cancelledBookingFreesItsSlot() {
        BookingResponse first = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        bookings.findById(first.id()).orElseThrow().cancel();

        BookingResponse again = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));

        assertThat(again.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void rejectsStartInThePast() {
        assertThatThrownBy(() -> service.book(SLUG, haircutAt(TODAY.atTime(9, 30))))
                .isInstanceOf(InvalidBookingException.class);
    }

    @Test
    void rejectsAppointmentThatRunsPastClosingTime() {
        assertThatThrownBy(() -> service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(13, 45))))
                .isInstanceOf(InvalidBookingException.class);
    }

    @Test
    void acceptsAppointmentThatEndsExactlyAtClosingTime() {
        BookingResponse response = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(13, 30)));

        assertThat(response.endsAt().toLocalTime()).isEqualTo(LocalTime.of(14, 0));
    }

    @Test
    void rejectsAppointmentDuringTheMiddayBreak() {
        assertThatThrownBy(() -> service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(15, 0))))
                .isInstanceOf(InvalidBookingException.class);
    }

    @Test
    void rejectsDayWhenTheShopIsClosed() {
        assertThatThrownBy(() -> service.book(SLUG, haircutAt(SUNDAY.atTime(10, 0))))
                .isInstanceOf(InvalidBookingException.class);
    }

    @Test
    void reportsUnknownBusinessAsNotFound() {
        assertThatThrownBy(() -> service.book("unknown", haircutAt(NEXT_MONDAY.atTime(10, 0))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void reportsOfferingOfAnotherBusinessAsNotFound() {
        BookingRequest request = new BookingRequest(shop.salonColour().getId(),
                NEXT_MONDAY.atTime(10, 0), "Nikos P", PHONE, "nikos@example.com");

        assertThatThrownBy(() -> service.book(SLUG, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void reportsInactiveOfferingAsNotFound() {
        shop.haircut().deactivate();

        assertThatThrownBy(() -> service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0))))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private BookingRequest haircutAt(LocalDateTime start) {
        return new BookingRequest(shop.haircut().getId(), start, "Nikos P", PHONE,
                "nikos@example.com");
    }
}
