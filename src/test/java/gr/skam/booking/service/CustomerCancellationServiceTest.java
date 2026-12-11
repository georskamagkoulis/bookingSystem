package gr.skam.booking.service;

import java.time.LocalDateTime;

import gr.skam.booking.dto.CancellationResponse;
import gr.skam.booking.entity.Booking;
import gr.skam.booking.entity.BookingContact;
import gr.skam.booking.entity.BookingStatus;
import gr.skam.booking.entity.Customer;
import gr.skam.booking.exception.ResourceNotFoundException;
import gr.skam.booking.repository.BookingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import static gr.skam.booking.service.ServiceTestSupport.NEXT_MONDAY;
import static gr.skam.booking.service.ServiceTestSupport.NOW;
import static gr.skam.booking.service.ServiceTestSupport.TODAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests cancelling with the reminder's secret link, against H2 and with the clock fixed
 * at Monday 2 March 2026, 10:05 in Athens.
 */
@DataJpaTest
@Import({DefaultCustomerCancellationService.class, DefaultOwnerBookingService.class,
        ServiceTestSupport.FixedClockConfig.class})
class CustomerCancellationServiceTest {

    /** A well-formed token; the test stores its hash on the booking, as a reminder would. */
    private static final String TOKEN = "Zm9yLXRlc3RzLW9ubHktbm90LWEtcmVhbC10b2tlbiE";
    private static final String OTHER_TOKEN = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";

    private final CustomerCancellationService service;
    private final OwnerBookingService ownerBookings;
    private final TestEntityManager em;
    private final BookingRepository bookings;

    private ServiceTestSupport.Shop shop;
    private Customer nikos;

    CustomerCancellationServiceTest(CustomerCancellationService service,
            OwnerBookingService ownerBookings, TestEntityManager em,
            BookingRepository bookings) {
        this.service = service;
        this.ownerBookings = ownerBookings;
        this.em = em;
        this.bookings = bookings;
    }

    @BeforeEach
    void setUp() {
        shop = ServiceTestSupport.saveShops(em);
        nikos = em.persist(new Customer(shop.barber(), "6912345678"));
    }

    @Test
    void findShowsTheBookingWithoutPersonalDataAndWithoutCancelling() {
        Booking booking = bookingWithToken(NEXT_MONDAY.atTime(10, 0));

        CancellationResponse response = service.find(TOKEN);

        assertThat(response).isEqualTo(new CancellationResponse("Kostas Barber", "Haircut",
                NEXT_MONDAY.atTime(10, 0), BookingStatus.CONFIRMED));
        assertThat(reloaded(booking).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void cancelCancelsAndFreesTheSlot() {
        Booking booking = bookingWithToken(NEXT_MONDAY.atTime(10, 0));

        CancellationResponse response = service.cancel(TOKEN);

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(reloaded(booking).getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(bookings.findConfirmedOverlapping(shop.barber().getId(),
                NEXT_MONDAY.atTime(10, 0), NEXT_MONDAY.atTime(10, 30))).isEmpty();
    }

    @Test
    void theLinkIsDeadOnceUsed() {
        bookingWithToken(NEXT_MONDAY.atTime(10, 0));
        service.cancel(TOKEN);

        assertNotFound(TOKEN);
    }

    @Test
    void theLinkIsDeadOnceTheOwnerCancels() {
        Booking booking = bookingWithToken(NEXT_MONDAY.atTime(10, 0));

        ownerBookings.cancel(shop.barber().getId(), booking.getId());

        assertNotFound(TOKEN);
    }

    @Test
    void aStartedAppointmentLooksLikeAnUnknownToken() {
        // "Now" is 10:05.
        Booking booking = bookingWithToken(TODAY.atTime(10, 0));

        assertNotFound(TOKEN);
        assertThat(reloaded(booking).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void everyTokenThatOpensNothingGetsTheSameNotFound() {
        bookingWithToken(NEXT_MONDAY.atTime(10, 0));
        String storedHash = CancelTokens.hash(TOKEN);

        for (String wrong : new String[] {OTHER_TOKEN, "short", TOKEN + "A", storedHash}) {
            assertNotFound(wrong);
        }
    }

    private void assertNotFound(String token) {
        assertThatThrownBy(() -> service.find(token))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Booking not found");
        assertThatThrownBy(() -> service.cancel(token))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Booking not found");
    }

    private Booking bookingWithToken(LocalDateTime start) {
        Booking booking = new Booking(shop.haircut(), nikos,
                new BookingContact("Nikos P", "nikos@example.com"), start, NOW);
        booking.replaceCancelTokenHash(CancelTokens.hash(TOKEN));
        em.persist(booking);
        em.flush();
        em.clear();
        return booking;
    }

    // Reads the row again, so the test checks what was written, not the cached object.
    private Booking reloaded(Booking booking) {
        em.flush();
        em.clear();
        return bookings.findById(booking.getId()).orElseThrow();
    }
}
