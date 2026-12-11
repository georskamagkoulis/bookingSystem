package gr.skam.booking.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import gr.skam.booking.dto.BookingRequest;
import gr.skam.booking.dto.BookingResponse;
import gr.skam.booking.dto.OwnerBookingResponse;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.BookingStatus;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.entity.OpeningHours;
import gr.skam.booking.entity.ServiceOffering;
import gr.skam.booking.exception.BookingConflictException;
import gr.skam.booking.exception.BookingLimitExceededException;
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
import static gr.skam.booking.service.ServiceTestSupport.NOW;
import static gr.skam.booking.service.ServiceTestSupport.SUNDAY;
import static gr.skam.booking.service.ServiceTestSupport.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the booking rules against a real (H2) database, so the overlap query and the
 * lock run for real instead of being mocked.
 */
@DataJpaTest
@Import({DefaultBookingService.class, BookingHorizon.class, ShopLookup.class,
        ServiceTestSupport.FixedClockConfig.class})
class BookingServiceTest {

    private static final String SLUG = "kostas-barber";
    private static final String PHONE = "6912345678";
    private static final String CANONICAL_PHONE = "+306912345678";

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
        assertThat(customers.findByBusinessIdAndPhone(shop.barber().getId(),
                CANONICAL_PHONE)).isPresent();
    }

    @Test
    void reusesReturningCustomerByPhone() {
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(11, 0)));

        assertThat(customers.count()).isEqualTo(1);
    }

    @Test
    void samePhoneInAnyFormatIsOneCustomerStoredInCanonicalForm() {
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        service.book(SLUG, haircutWithPhoneAt("+306912345678", NEXT_MONDAY.atTime(11, 0)));

        assertThat(customers.findAll()).singleElement()
                .extracting(Customer::getPhone)
                .isEqualTo(CANONICAL_PHONE);
    }

    @Test
    void phoneFormatsShareTheBookingLimit() {
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        service.book(SLUG, haircutWithPhoneAt("+306912345678", NEXT_MONDAY.atTime(11, 0)));

        assertThatThrownBy(() -> service.book(SLUG,
                haircutWithPhoneAt("00306912345678", NEXT_MONDAY.atTime(12, 0))))
                .isInstanceOf(BookingLimitExceededException.class);
    }

    @Test
    void samePhoneWithOtherDetailsKeepsEachBookingsOwnContact() {
        BookingResponse first = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        BookingResponse second = service.book(SLUG, new BookingRequest(shop.haircut().getId(),
                NEXT_MONDAY.atTime(11, 0), "Someone Else", PHONE, "attacker@example.com"));

        OwnerBookingResponse firstView = ownerView(first.id());
        OwnerBookingResponse secondView = ownerView(second.id());

        assertThat(customers.count()).isEqualTo(1);
        assertThat(firstView.customerName()).isEqualTo("Nikos P");
        assertThat(firstView.customerEmail()).isEqualTo("nikos@example.com");
        assertThat(secondView.customerName()).isEqualTo("Someone Else");
        assertThat(secondView.customerEmail()).isEqualTo("attacker@example.com");
        assertThat(bookings.findById(first.id()).orElseThrow().getContactEmail())
                .contains("nikos@example.com");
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
    void allowsTwoUpcomingBookingsPerPhoneAndRejectsTheThird() {
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(11, 0)));

        assertThatThrownBy(() -> service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(12, 0))))
                .isInstanceOf(BookingLimitExceededException.class)
                .hasMessage("This booking cannot be completed online; please call the shop");
        assertThat(bookings.count()).isEqualTo(2);
    }

    @Test
    void limitIsPerPhone() {
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(11, 0)));

        BookingResponse other = service.book(SLUG, new BookingRequest(shop.haircut().getId(),
                NEXT_MONDAY.atTime(12, 0), "Eleni K", "6998765432", null));

        assertThat(other.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void cancelledBookingsDoNotCountTowardsTheLimit() {
        BookingResponse first = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(11, 0)));
        bookings.findById(first.id()).orElseThrow().cancel();

        BookingResponse third = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(12, 0)));

        assertThat(third.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void startedBookingsDoNotCountTowardsTheLimit() {
        // "Now" is 10:05: one appointment is over, the other started exactly at 10:05.
        Customer nikos = em.persist(new Customer(shop.barber(), CANONICAL_PHONE));
        persistBooking(shop.haircut(), nikos, TODAY.atTime(9, 0));
        persistBooking(shop.haircut(), nikos, TODAY.atTime(10, 5));

        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        BookingResponse second = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(11, 0)));

        assertThat(second.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void bookingsAtAnotherShopDoNotCountTowardsTheLimit() {
        Customer atSalon = em.persist(new Customer(shop.salon(), CANONICAL_PHONE));
        persistBooking(shop.salonColour(), atSalon, NEXT_MONDAY.atTime(10, 0));
        persistBooking(shop.salonColour(), atSalon, NEXT_MONDAY.atTime(12, 0));

        service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(10, 0)));
        BookingResponse second = service.book(SLUG, haircutAt(NEXT_MONDAY.atTime(11, 0)));

        assertThat(second.status()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void rejectsStartInThePast() {
        assertThatThrownBy(() -> service.book(SLUG, haircutAt(TODAY.atTime(9, 30))))
                .isInstanceOf(InvalidBookingException.class);
    }

    @Test
    void acceptsTheLastDayOfTheHorizonAndRejectsTheDayAfter() {
        // Day 90 is a Sunday; open the shop that day so only the horizon can reject.
        LocalDate lastDay = TODAY.plusDays(90);
        em.persist(new OpeningHours(shop.barber(), lastDay.getDayOfWeek(), LocalTime.of(9, 0),
                LocalTime.of(14, 0)));

        BookingResponse onLastDay = service.book(SLUG, haircutAt(lastDay.atTime(13, 30)));

        assertThat(onLastDay.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThatThrownBy(() -> service.book(SLUG, haircutAt(lastDay.plusDays(1).atTime(10, 0))))
                .isInstanceOf(InvalidBookingException.class)
                .hasMessageContaining("90 days");
    }

    @Test
    void rejectsExtremeStartsWithoutDateArithmeticErrors() {
        assertThatThrownBy(() -> service.book(SLUG, haircutAt(LocalDateTime.MAX)))
                .isInstanceOf(InvalidBookingException.class);
        assertThatThrownBy(() -> service.book(SLUG, haircutAt(LocalDateTime.MIN)))
                .isInstanceOf(InvalidBookingException.class);
        assertThatThrownBy(() -> service.book(SLUG,
                haircutAt(LocalDateTime.of(9999, 12, 31, 23, 50))))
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

    // Bypasses the service, to set up bookings it would refuse, such as ones in the past.
    private void persistBooking(ServiceOffering offering, Customer customer,
            LocalDateTime start) {
        em.persist(new Booking(offering, customer,
                new BookingContact("Nikos P", "nikos@example.com"), start, NOW));
        em.flush();
    }

    // Reloads from the database, so the test does not just read back the objects it made.
    private OwnerBookingResponse ownerView(long bookingId) {
        em.flush();
        em.clear();
        return OwnerBookingResponse.from(bookings.findById(bookingId).orElseThrow());
    }

    private BookingRequest haircutAt(LocalDateTime start) {
        return haircutWithPhoneAt(PHONE, start);
    }

    private BookingRequest haircutWithPhoneAt(String phone, LocalDateTime start) {
        return new BookingRequest(shop.haircut().getId(), start, "Nikos P", phone,
                "nikos@example.com");
    }
}
